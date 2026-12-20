package com.retailanalytics.controller;

import com.retailanalytics.dto.DatasetImportSummary;
import com.retailanalytics.dto.DatasetValidationResult;
import com.retailanalytics.entity.DatasetImportHistory;
import com.retailanalytics.service.DatasetImportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetImportService datasetImportService;

    public DatasetController(DatasetImportService datasetImportService) {
        this.datasetImportService = datasetImportService;
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DatasetValidationResult preview(@RequestParam("type") String type,
                                           @RequestParam("file") MultipartFile file) {
        return datasetImportService.previewDataset(type, file);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DatasetImportSummary importData(@RequestParam("type") String type,
                                           @RequestParam("file") MultipartFile file) {
        return datasetImportService.importDataset(type, file);
    }

    @GetMapping("/history")
    public List<DatasetImportHistory> history() {
        return datasetImportService.getImportHistory();
    }

    @GetMapping("/templates/{type}/{format}")
    public ResponseEntity<byte[]> downloadTemplate(@PathVariable String type, @PathVariable String format) {
        byte[] content = datasetImportService.generateTemplate(type, format);
        String ext = "csv".equalsIgnoreCase(format) ? "csv" : "xlsx";
        String filename = type.toLowerCase() + "_template." + ext;
        MediaType mediaType = "csv".equalsIgnoreCase(format)
                ? MediaType.parseMediaType("text/csv")
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(mediaType)
                .body(content);
    }
}
