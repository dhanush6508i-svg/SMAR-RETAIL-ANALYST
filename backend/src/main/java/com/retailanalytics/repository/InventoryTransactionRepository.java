package com.retailanalytics.repository;

import com.retailanalytics.entity.InventoryTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {
    @Query("SELECT it FROM InventoryTransaction it JOIN FETCH it.product ORDER BY it.recordedAt DESC")
    List<InventoryTransaction> findAllWithProductOrderByRecordedAtDesc();
}
