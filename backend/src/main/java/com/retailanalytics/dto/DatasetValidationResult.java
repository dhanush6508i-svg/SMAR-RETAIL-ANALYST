package com.retailanalytics.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DatasetValidationResult {
    private String datasetType;
    private String fileName;
    private int totalRows;
    private int validRows;
    private int duplicateRows;
    private int invalidRows;
    private List<String> columns = new ArrayList<>();
    private List<Map<String, String>> previewRows = new ArrayList<>();
    private List<RowError> rowErrors = new ArrayList<>();
    private Map<String, DatasetValidationResult> sheetResults;

    public static class RowError {
        private int rowNumber;
        private String sheetName;
        private String message;

        public RowError(int rowNumber, String sheetName, String message) {
            this.rowNumber = rowNumber;
            this.sheetName = sheetName;
            this.message = message;
        }

        public int getRowNumber() { return rowNumber; }
        public String getSheetName() { return sheetName; }
        public String getMessage() { return message; }
    }

    public String getDatasetType() { return datasetType; }
    public void setDatasetType(String datasetType) { this.datasetType = datasetType; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }
    public int getValidRows() { return validRows; }
    public void setValidRows(int validRows) { this.validRows = validRows; }
    public int getDuplicateRows() { return duplicateRows; }
    public void setDuplicateRows(int duplicateRows) { this.duplicateRows = duplicateRows; }
    public int getInvalidRows() { return invalidRows; }
    public void setInvalidRows(int invalidRows) { this.invalidRows = invalidRows; }
    public List<String> getColumns() { return columns; }
    public void setColumns(List<String> columns) { this.columns = columns; }
    public List<Map<String, String>> getPreviewRows() { return previewRows; }
    public void setPreviewRows(List<Map<String, String>> previewRows) { this.previewRows = previewRows; }
    public List<RowError> getRowErrors() { return rowErrors; }
    public void setRowErrors(List<RowError> rowErrors) { this.rowErrors = rowErrors; }
    public Map<String, DatasetValidationResult> getSheetResults() { return sheetResults; }
    public void setSheetResults(Map<String, DatasetValidationResult> sheetResults) { this.sheetResults = sheetResults; }
}
