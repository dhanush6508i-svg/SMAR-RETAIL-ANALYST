package com.retailanalytics.repository;

import com.retailanalytics.entity.DatasetImportHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DatasetImportHistoryRepository extends JpaRepository<DatasetImportHistory, Long> {
    List<DatasetImportHistory> findAllByOrderByImportedAtDesc();
}
