package com.retailanalytics.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DatasetImportSummary {
    private String datasetType;
    private String fileName;
    private int totalRows;
    private int successCount;
    private int skippedCount;
    private int failedCount;
    private String status;
    private List<DatasetValidationResult.RowError> rowErrors = new ArrayList<>();
    private Map<String, DatasetImportSummary> sheetSummaries;

    public String getDatasetType() { return datasetType; }
    public void setDatasetType(String datasetType) { this.datasetType = datasetType; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }
    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }
    public int getSkippedCount() { return skippedCount; }
    public void setSkippedCount(int skippedCount) { this.skippedCount = skippedCount; }
    public int getFailedCount() { return failedCount; }
    public void setFailedCount(int failedCount) { this.failedCount = failedCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public List<DatasetValidationResult.RowError> getRowErrors() { return rowErrors; }
    public void setRowErrors(List<DatasetValidationResult.RowError> rowErrors) { this.rowErrors = rowErrors; }
    public Map<String, DatasetImportSummary> getSheetSummaries() { return sheetSummaries; }
    public void setSheetSummaries(Map<String, DatasetImportSummary> sheetSummaries) { this.sheetSummaries = sheetSummaries; }
}
