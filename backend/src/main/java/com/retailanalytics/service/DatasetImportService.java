package com.retailanalytics.service;

import com.opencsv.CSVReader;
import com.retailanalytics.dto.DatasetImportSummary;
import com.retailanalytics.dto.DatasetValidationResult;
import com.retailanalytics.entity.*;
import com.retailanalytics.exception.BusinessValidationException;
import com.retailanalytics.repository.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DatasetImportService {

    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final DatasetImportHistoryRepository historyRepository;

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    );

    public DatasetImportService(ProductRepository productRepository,
                                CustomerRepository customerRepository,
                                SaleRepository saleRepository,
                                InventoryTransactionRepository inventoryTransactionRepository,
                                DatasetImportHistoryRepository historyRepository) {
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.saleRepository = saleRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
        this.historyRepository = historyRepository;
    }

    public List<DatasetImportHistory> getImportHistory() {
        return historyRepository.findAllByOrderByImportedAtDesc();
    }

    public DatasetValidationResult previewDataset(String datasetType, MultipartFile file) {
        validateFile(file);
        String type = datasetType.trim().toUpperCase();
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload";

        if ("WORKBOOK".equals(type)) {
            return previewWorkbook(file, fileName);
        }

        List<Map<String, String>> rows = parseSingleDataset(file, fileName);
        return validateRows(type, fileName, null, rows);
    }

    @Transactional
    public DatasetImportSummary importDataset(String datasetType, MultipartFile file) {
        validateFile(file);
        String type = datasetType.trim().toUpperCase();
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload";

        if ("WORKBOOK".equals(type)) {
            return importWorkbook(file, fileName);
        }

        List<Map<String, String>> rows = parseSingleDataset(file, fileName);
        DatasetImportSummary summary = executeImport(type, fileName, null, rows);
        saveHistory(summary);
        return summary;
    }

    private DatasetValidationResult previewWorkbook(MultipartFile file, String fileName) {
        Map<String, List<Map<String, String>>> sheets = parseExcelWorkbook(file);
        DatasetValidationResult root = new DatasetValidationResult();
        root.setDatasetType("WORKBOOK");
        root.setFileName(fileName);
        Map<String, DatasetValidationResult> sheetResults = new LinkedHashMap<>();

        int total = 0, valid = 0, dup = 0, inv = 0;
        for (String targetType : List.of("PRODUCTS", "CUSTOMERS", "SALES", "INVENTORY")) {
            List<Map<String, String>> rows = findSheetRows(sheets, targetType);
            if (rows != null) {
                DatasetValidationResult sr = validateRows(targetType, fileName, targetType, rows);
                sheetResults.put(targetType, sr);
                total += sr.getTotalRows();
                valid += sr.getValidRows();
                dup += sr.getDuplicateRows();
                inv += sr.getInvalidRows();
                root.getRowErrors().addAll(sr.getRowErrors());
            }
        }
        if (sheetResults.isEmpty()) {
            throw new BusinessValidationException("Workbook must contain sheets named Products, Customers, Sales, or Inventory.");
        }
        root.setTotalRows(total);
        root.setValidRows(valid);
        root.setDuplicateRows(dup);
        root.setInvalidRows(inv);
        root.setSheetResults(sheetResults);
        return root;
    }

    private DatasetImportSummary importWorkbook(MultipartFile file, String fileName) {
        Map<String, List<Map<String, String>>> sheets = parseExcelWorkbook(file);
        DatasetImportSummary root = new DatasetImportSummary();
        root.setDatasetType("WORKBOOK");
        root.setFileName(fileName);
        Map<String, DatasetImportSummary> sheetSummaries = new LinkedHashMap<>();

        int total = 0, success = 0, skipped = 0, failed = 0;
        // Order matters: Products & Customers first, then Sales & Inventory
        for (String targetType : List.of("PRODUCTS", "CUSTOMERS", "SALES", "INVENTORY")) {
            List<Map<String, String>> rows = findSheetRows(sheets, targetType);
            if (rows != null) {
                DatasetImportSummary s = executeImport(targetType, fileName, targetType, rows);
                sheetSummaries.put(targetType, s);
                total += s.getTotalRows();
                success += s.getSuccessCount();
                skipped += s.getSkippedCount();
                failed += s.getFailedCount();
                root.getRowErrors().addAll(s.getRowErrors());
            }
        }
        if (sheetSummaries.isEmpty()) {
            throw new BusinessValidationException("No recognized sheets (Products, Customers, Sales, Inventory) found in workbook.");
        }
        root.setTotalRows(total);
        root.setSuccessCount(success);
        root.setSkippedCount(skipped);
        root.setFailedCount(failed);
        root.setStatus(failed == 0 ? "COMPLETED" : (success > 0 ? "PARTIAL" : "FAILED"));
        root.setSheetSummaries(sheetSummaries);
        saveHistory(root);
        return root;
    }

    private List<Map<String, String>> findSheetRows(Map<String, List<Map<String, String>>> sheets, String targetType) {
        for (Map.Entry<String, List<Map<String, String>>> e : sheets.entrySet()) {
            String key = e.getKey().trim().toUpperCase();
            if (key.equals(targetType) || key.startsWith(targetType.substring(0, 4))) {
                return e.getValue();
            }
        }
        return null;
    }

    private DatasetValidationResult validateRows(String type, String fileName, String sheetName, List<Map<String, String>> rows) {
        DatasetValidationResult res = new DatasetValidationResult();
        res.setDatasetType(type);
        res.setFileName(fileName);
        res.setTotalRows(rows.size());
        if (!rows.isEmpty()) {
            res.setColumns(new ArrayList<>(rows.get(0).keySet()));
            res.setPreviewRows(rows.stream().limit(10).collect(Collectors.toList()));
        }

        Set<String> seenKeys = new HashSet<>();
        Map<String, Product> existingProducts = productRepository.findAll().stream()
                .collect(Collectors.toMap(p -> p.getSku().toUpperCase(), p -> p, (a, b) -> a));
        Map<String, Customer> existingCustomers = customerRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCustomerCode().toUpperCase(), c -> c, (a, b) -> a));

        int valid = 0, duplicate = 0, invalid = 0;

        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2;
            Map<String, String> r = rows.get(i);
            try {
                switch (type) {
                    case "PRODUCTS" -> {
                        String sku = reqStr(r, "sku");
                        reqStr(r, "product_name");
                        reqStr(r, "category");
                        parseNonNegDecimal(r, "price");
                        parseNonNegInt(r, "stock_quantity");
                        parseNonNegInt(r, "reorder_level");
                        String key = sku.toUpperCase();
                        if (existingProducts.containsKey(key) || !seenKeys.add(key)) {
                            duplicate++;
                        } else {
                            valid++;
                        }
                    }
                    case "CUSTOMERS" -> {
                        String code = reqStr(r, "customer_code");
                        reqStr(r, "customer_name");
                        String key = code.toUpperCase();
                        if (existingCustomers.containsKey(key) || !seenKeys.add(key)) {
                            duplicate++;
                        } else {
                            valid++;
                        }
                    }
                    case "SALES" -> {
                        String sku = reqStr(r, "product_sku").toUpperCase();
                        if (!existingProducts.containsKey(sku) && sheetName == null) {
                            throw new IllegalArgumentException("Unknown product_sku: " + sku);
                        }
                        String custCode = optStr(r, "customer_code");
                        if (!custCode.isEmpty() && !existingCustomers.containsKey(custCode.toUpperCase()) && sheetName == null) {
                            throw new IllegalArgumentException("Unknown customer_code: " + custCode);
                        }
                        int qty = parsePositiveInt(r, "quantity");
                        LocalDate date = parseDate(reqStr(r, "sale_date"));
                        String unitPriceStr = optStr(r, "unit_price");
                        BigDecimal unitPrice = !unitPriceStr.isEmpty() ? new BigDecimal(unitPriceStr)
                                : (existingProducts.containsKey(sku) ? existingProducts.get(sku).getPrice() : BigDecimal.ZERO);
                        String txId = optStr(r, "transaction_id");
                        String dedupKey = !txId.isEmpty() ? "TX:" + txId : "HASH:" + computeSaleHash(sku, custCode, date, qty, unitPrice);
                        if (!seenKeys.add(dedupKey)) {
                            duplicate++;
                        } else {
                            valid++;
                        }
                    }
                    case "INVENTORY" -> {
                        String sku = reqStr(r, "product_sku").toUpperCase();
                        if (!existingProducts.containsKey(sku) && sheetName == null) {
                            throw new IllegalArgumentException("Unknown product_sku: " + sku);
                        }
                        parseNonNegInt(r, "available_stock");
                        if (!optStr(r, "reorder_level").isEmpty()) {
                            parseNonNegInt(r, "reorder_level");
                        }
                        valid++;
                    }
                    default -> throw new BusinessValidationException("Unsupported dataset type: " + type);
                }
            } catch (Exception ex) {
                invalid++;
                res.getRowErrors().add(new DatasetValidationResult.RowError(rowNum, sheetName, ex.getMessage()));
            }
        }

        res.setValidRows(valid);
        res.setDuplicateRows(duplicate);
        res.setInvalidRows(invalid);
        return res;
    }

    private DatasetImportSummary executeImport(String type, String fileName, String sheetName, List<Map<String, String>> rows) {
        DatasetImportSummary summary = new DatasetImportSummary();
        summary.setDatasetType(type);
        summary.setFileName(fileName);
        summary.setTotalRows(rows.size());

        int success = 0, skipped = 0, failed = 0;

        switch (type) {
            case "PRODUCTS" -> {
                Set<String> existingSkus = productRepository.findAll().stream()
                        .map(p -> p.getSku().toUpperCase()).collect(Collectors.toSet());
                List<Product> batch = new ArrayList<>();
                for (int i = 0; i < rows.size(); i++) {
                    int rowNum = i + 2;
                    Map<String, String> r = rows.get(i);
                    try {
                        String sku = reqStr(r, "sku").toUpperCase();
                        if (existingSkus.contains(sku)) {
                            skipped++;
                            continue;
                        }
                        Product p = new Product();
                        p.setSku(sku);
                        p.setProductName(reqStr(r, "product_name"));
                        p.setCategory(reqStr(r, "category"));
                        p.setPrice(parseNonNegDecimal(r, "price"));
                        p.setStockQuantity(parseNonNegInt(r, "stock_quantity"));
                        p.setReorderLevel(parseNonNegInt(r, "reorder_level"));
                        batch.add(p);
                        existingSkus.add(sku);
                        success++;
                    } catch (Exception ex) {
                        failed++;
                        summary.getRowErrors().add(new DatasetValidationResult.RowError(rowNum, sheetName, ex.getMessage()));
                    }
                }
                if (!batch.isEmpty()) productRepository.saveAll(batch);
            }
            case "CUSTOMERS" -> {
                Set<String> existingCodes = customerRepository.findAll().stream()
                        .map(c -> c.getCustomerCode().toUpperCase()).collect(Collectors.toSet());
                List<Customer> batch = new ArrayList<>();
                for (int i = 0; i < rows.size(); i++) {
                    int rowNum = i + 2;
                    Map<String, String> r = rows.get(i);
                    try {
                        String code = reqStr(r, "customer_code").toUpperCase();
                        if (existingCodes.contains(code)) {
                            skipped++;
                            continue;
                        }
                        Customer c = new Customer();
                        c.setCustomerCode(code);
                        c.setCustomerName(reqStr(r, "customer_name"));
                        c.setEmail(optStr(r, "email"));
                        c.setPhoneNumber(optStr(r, "phone"));
                        c.setCity(optStr(r, "city"));
                        c.setRegistrationDate(LocalDate.now());
                        batch.add(c);
                        existingCodes.add(code);
                        success++;
                    } catch (Exception ex) {
                        failed++;
                        summary.getRowErrors().add(new DatasetValidationResult.RowError(rowNum, sheetName, ex.getMessage()));
                    }
                }
                if (!batch.isEmpty()) customerRepository.saveAll(batch);
            }
            case "SALES" -> {
                // Historical sales bulk import: idempotent via external_transaction_id or SHA-256 dedup_hash.
                // Does NOT subtract current inventory repeatedly so stock levels remain consistent.
                Map<String, Product> productMap = productRepository.findAll().stream()
                        .collect(Collectors.toMap(p -> p.getSku().toUpperCase(), p -> p, (a, b) -> a));
                Map<String, Customer> customerMap = customerRepository.findAll().stream()
                        .collect(Collectors.toMap(c -> c.getCustomerCode().toUpperCase(), c -> c, (a, b) -> a));

                Set<String> incomingTxIds = rows.stream()
                        .map(r -> optStr(r, "transaction_id"))
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toSet());
                Set<String> existingTxIds = incomingTxIds.isEmpty() ? new HashSet<>()
                        : new HashSet<>(saleRepository.findExistingExternalTransactionIds(incomingTxIds));

                Set<String> seenHashes = new HashSet<>();
                List<Sale> candidateBatch = new ArrayList<>();
                Set<String> incomingHashes = new HashSet<>();

                for (int i = 0; i < rows.size(); i++) {
                    int rowNum = i + 2;
                    Map<String, String> r = rows.get(i);
                    try {
                        String sku = reqStr(r, "product_sku").toUpperCase();
                        Product product = productMap.get(sku);
                        if (product == null) throw new IllegalArgumentException("Product SKU not found: " + sku);

                        String custCode = optStr(r, "customer_code").toUpperCase();
                        Customer customer = null;
                        if (!custCode.isEmpty()) {
                            customer = customerMap.get(custCode);
                            if (customer == null) throw new IllegalArgumentException("Customer code not found: " + custCode);
                        }

                        int qty = parsePositiveInt(r, "quantity");
                        LocalDate saleDate = parseDate(reqStr(r, "sale_date"));
                        String unitPriceStr = optStr(r, "unit_price");
                        BigDecimal unitPrice = !unitPriceStr.isEmpty()
                                ? new BigDecimal(unitPriceStr) : product.getPrice();
                        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                            throw new IllegalArgumentException("unit_price cannot be negative");
                        }

                        String txId = optStr(r, "transaction_id");
                        String dedupHash = computeSaleHash(sku, custCode, saleDate, qty, unitPrice);

                        if (!txId.isEmpty() && existingTxIds.contains(txId)) {
                            skipped++;
                            continue;
                        }
                        if (txId.isEmpty() && !seenHashes.add(dedupHash)) {
                            skipped++;
                            continue;
                        }

                        Sale sale = new Sale();
                        sale.setExternalTransactionId(txId.isEmpty() ? null : txId);
                        sale.setDedupHash(txId.isEmpty() ? dedupHash : null);
                        sale.setProduct(product);
                        sale.setCustomer(customer);
                        sale.setQuantity(qty);
                        sale.setUnitPrice(unitPrice);
                        sale.setTotalAmount(unitPrice.multiply(BigDecimal.valueOf(qty)));
                        sale.setTransactionDate(saleDate);
                        sale.setSource("DATASET_IMPORT");

                        candidateBatch.add(sale);
                        if (!txId.isEmpty()) existingTxIds.add(txId);
                        else incomingHashes.add(dedupHash);
                    } catch (Exception ex) {
                        failed++;
                        summary.getRowErrors().add(new DatasetValidationResult.RowError(rowNum, sheetName, ex.getMessage()));
                    }
                }

                Set<String> existingHashes = incomingHashes.isEmpty() ? Collections.emptySet()
                        : saleRepository.findExistingDedupHashes(incomingHashes);

                List<Sale> toSave = new ArrayList<>();
                for (Sale s : candidateBatch) {
                    if (s.getDedupHash() != null && existingHashes.contains(s.getDedupHash())) {
                        skipped++;
                    } else {
                        toSave.add(s);
                        success++;
                    }
                }
                if (!toSave.isEmpty()) saleRepository.saveAll(toSave);
            }
            case "INVENTORY" -> {
                Map<String, Product> productMap = productRepository.findAll().stream()
                        .collect(Collectors.toMap(p -> p.getSku().toUpperCase(), p -> p, (a, b) -> a));
                List<Product> updatedProducts = new ArrayList<>();
                List<InventoryTransaction> auditLogs = new ArrayList<>();

                for (int i = 0; i < rows.size(); i++) {
                    int rowNum = i + 2;
                    Map<String, String> r = rows.get(i);
                    try {
                        String sku = reqStr(r, "product_sku").toUpperCase();
                        Product p = productMap.get(sku);
                        if (p == null) throw new IllegalArgumentException("Product SKU not found: " + sku);

                        int newStock = parseNonNegInt(r, "available_stock");
                        int prevStock = p.getStockQuantity();
                        int newReorder = !optStr(r, "reorder_level").isEmpty()
                                ? parseNonNegInt(r, "reorder_level") : p.getReorderLevel();

                        if (prevStock == newStock && p.getReorderLevel() == newReorder) {
                            skipped++;
                            continue;
                        }

                        p.setStockQuantity(newStock);
                        p.setReorderLevel(newReorder);
                        updatedProducts.add(p);

                        InventoryTransaction tx = new InventoryTransaction();
                        tx.setProduct(p);
                        tx.setChangeType("DATASET_IMPORT");
                        tx.setQuantityChange(newStock - prevStock);
                        tx.setPreviousStock(prevStock);
                        tx.setNewStock(newStock);
                        tx.setReferenceNote("Bulk inventory import (" + fileName + ")");
                        auditLogs.add(tx);
                        success++;
                    } catch (Exception ex) {
                        failed++;
                        summary.getRowErrors().add(new DatasetValidationResult.RowError(rowNum, sheetName, ex.getMessage()));
                    }
                }
                if (!updatedProducts.isEmpty()) productRepository.saveAll(updatedProducts);
                if (!auditLogs.isEmpty()) inventoryTransactionRepository.saveAll(auditLogs);
            }
            default -> throw new BusinessValidationException("Unsupported dataset type: " + type);
        }

        summary.setSuccessCount(success);
        summary.setSkippedCount(skipped);
        summary.setFailedCount(failed);
        summary.setStatus(failed == 0 ? "COMPLETED" : (success > 0 ? "PARTIAL" : "FAILED"));
        return summary;
    }

    private void saveHistory(DatasetImportSummary summary) {
        DatasetImportHistory h = new DatasetImportHistory();
        h.setDatasetType(summary.getDatasetType());
        h.setFileName(summary.getFileName());
        h.setTotalRows(summary.getTotalRows());
        h.setSuccessCount(summary.getSuccessCount());
        h.setSkippedCount(summary.getSkippedCount());
        h.setFailedCount(summary.getFailedCount());
        h.setStatus(summary.getStatus());
        if (!summary.getRowErrors().isEmpty()) {
            String errText = summary.getRowErrors().stream()
                    .limit(10)
                    .map(e -> "Row " + e.getRowNumber() + ": " + e.getMessage())
                    .collect(Collectors.joining("; "));
            h.setErrorSummary(errText);
        }
        historyRepository.save(h);
    }

    public byte[] generateTemplate(String datasetType, String format) {
        String type = datasetType.trim().toUpperCase();
        String fmt = format.trim().toLowerCase();

        Map<String, List<String>> headersMap = new LinkedHashMap<>();
        headersMap.put("PRODUCTS", List.of("sku", "product_name", "category", "price", "stock_quantity", "reorder_level"));
        headersMap.put("CUSTOMERS", List.of("customer_code", "customer_name", "email", "phone", "city"));
        headersMap.put("SALES", List.of("transaction_id", "product_sku", "customer_code", "quantity", "sale_date", "unit_price"));
        headersMap.put("INVENTORY", List.of("product_sku", "available_stock", "reorder_level", "inventory_update_date"));

        if ("csv".equals(fmt)) {
            List<String> cols = headersMap.get(type);
            if (cols == null) throw new BusinessValidationException("CSV template not available for type: " + type);
            String csv = String.join(",", cols) + "\n";
            return csv.getBytes(StandardCharsets.UTF_8);
        }

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if ("WORKBOOK".equals(type)) {
                for (Map.Entry<String, List<String>> e : headersMap.entrySet()) {
                    String name = e.getKey().substring(0, 1) + e.getKey().substring(1).toLowerCase();
                    createHeaderSheet(wb, name, e.getValue());
                }
            } else {
                List<String> cols = headersMap.get(type);
                if (cols == null) throw new BusinessValidationException("Unsupported template type: " + type);
                createHeaderSheet(wb, type, cols);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessValidationException("Failed to generate Excel template: " + e.getMessage());
        }
    }

    private void createHeaderSheet(Workbook wb, String sheetName, List<String> headers) {
        Sheet sheet = wb.createSheet(sheetName);
        Row row = sheet.createRow(0);
        for (int i = 0; i < headers.size(); i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(headers.get(i));
            sheet.setColumnWidth(i, 5000);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessValidationException("Uploaded file is empty.");
        }
    }

    private List<Map<String, String>> parseSingleDataset(MultipartFile file, String fileName) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".csv")) {
            return parseCsv(file);
        } else if (lower.endsWith(".xlsx") || lower.endsWith(".xls")) {
            Map<String, List<Map<String, String>>> sheets = parseExcelWorkbook(file);
            if (sheets.isEmpty()) throw new BusinessValidationException("Excel file contains no sheets.");
            return sheets.values().iterator().next();
        }
        throw new BusinessValidationException("Unsupported file format. Please upload .csv, .xlsx, or .xls files.");
    }

    private List<Map<String, String>> parseCsv(MultipartFile file) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (Reader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
             CSVReader csvReader = new CSVReader(reader)) {
            List<String[]> all = csvReader.readAll();
            if (all.size() < 2) return rows;
            String[] headers = all.get(0);
            for (int i = 1; i < all.size(); i++) {
                String[] line = all.get(i);
                if (Arrays.stream(line).allMatch(s -> s == null || s.trim().isEmpty())) continue;
                Map<String, String> row = new LinkedHashMap<>();
                for (int c = 0; c < headers.length; c++) {
                    String key = normalizeHeader(headers[c]);
                    String val = c < line.length && line[c] != null ? line[c].trim() : "";
                    row.put(key, val);
                }
                rows.add(row);
            }
            return rows;
        } catch (Exception e) {
            throw new BusinessValidationException("Failed to parse CSV file: " + e.getMessage());
        }
    }

    private Map<String, List<Map<String, String>>> parseExcelWorkbook(MultipartFile file) {
        Map<String, List<Map<String, String>>> result = new LinkedHashMap<>();
        DataFormatter formatter = new DataFormatter();
        try (InputStream is = file.getInputStream(); Workbook wb = WorkbookFactory.create(is)) {
            for (int s = 0; s < wb.getNumberOfSheets(); s++) {
                Sheet sheet = wb.getSheetAt(s);
                List<Map<String, String>> rows = new ArrayList<>();
                Row headerRow = sheet.getRow(0);
                if (headerRow == null) continue;

                List<String> headers = new ArrayList<>();
                for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                    Cell cell = headerRow.getCell(c);
                    headers.add(normalizeHeader(cell != null ? formatter.formatCellValue(cell) : ""));
                }

                for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    Map<String, String> map = new LinkedHashMap<>();
                    boolean hasValue = false;
                    for (int c = 0; c < headers.size(); c++) {
                        if (headers.get(c).isEmpty()) continue;
                        Cell cell = row.getCell(c);
                        String val = "";
                        if (cell != null) {
                            if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                                val = cell.getLocalDateTimeCellValue().toLocalDate().toString();
                            } else {
                                val = formatter.formatCellValue(cell).trim();
                            }
                        }
                        if (!val.isEmpty()) hasValue = true;
                        map.put(headers.get(c), val);
                    }
                    if (hasValue) rows.add(map);
                }
                result.put(sheet.getSheetName(), rows);
            }
            return result;
        } catch (Exception e) {
            throw new BusinessValidationException("Failed to parse Excel file: " + e.getMessage());
        }
    }

    private String normalizeHeader(String h) {
        if (h == null) return "";
        return h.replace("﻿", "").trim().toLowerCase().replace(" ", "_");
    }

    private String reqStr(Map<String, String> r, String key) {
        String v = r.getOrDefault(key, "").trim();
        if (v.isEmpty()) throw new IllegalArgumentException("Missing required field: " + key);
        return v;
    }

    private String optStr(Map<String, String> r, String key) {
        return r.getOrDefault(key, "").trim();
    }

    private BigDecimal parseNonNegDecimal(Map<String, String> r, String key) {
        String v = reqStr(r, key);
        BigDecimal bd = new BigDecimal(v);
        if (bd.compareTo(BigDecimal.ZERO) < 0) throw new IllegalArgumentException(key + " cannot be negative");
        return bd;
    }

    private int parseNonNegInt(Map<String, String> r, String key) {
        String v = reqStr(r, key);
        int n = (int) Double.parseDouble(v);
        if (n < 0) throw new IllegalArgumentException(key + " cannot be negative");
        return n;
    }

    private int parsePositiveInt(Map<String, String> r, String key) {
        String v = reqStr(r, key);
        int n = (int) Double.parseDouble(v);
        if (n <= 0) throw new IllegalArgumentException(key + " must be greater than 0");
        return n;
    }

    private LocalDate parseDate(String raw) {
        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                return LocalDate.parse(raw.trim(), fmt);
            } catch (DateTimeParseException ignored) {}
        }
        throw new IllegalArgumentException("Invalid date format: '" + raw + "'. Use YYYY-MM-DD.");
    }

    private String computeSaleHash(String sku, String custCode, LocalDate date, int qty, BigDecimal unitPrice) {
        try {
            String raw = sku + "|" + (custCode == null ? "" : custCode) + "|" + date + "|" + qty + "|" + unitPrice.stripTrailingZeros().toPlainString();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Unable to compute dedup hash", e);
        }
    }
}
