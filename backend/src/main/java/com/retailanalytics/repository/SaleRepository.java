package com.retailanalytics.repository;

import com.retailanalytics.entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    @Query("SELECT COALESCE(SUM(s.totalAmount), 0) FROM Sale s")
    BigDecimal sumTotalRevenue();

    @Query("SELECT s FROM Sale s JOIN FETCH s.product LEFT JOIN FETCH s.customer ORDER BY s.transactionDate DESC, s.saleId DESC")
    List<Sale> findAllWithRelations();

    @Query("SELECT s FROM Sale s JOIN FETCH s.product LEFT JOIN FETCH s.customer " +
           "WHERE (:startDate IS NULL OR s.transactionDate >= :startDate) " +
           "AND (:endDate IS NULL OR s.transactionDate <= :endDate) " +
           "AND (:productId IS NULL OR s.product.productId = :productId) " +
           "ORDER BY s.transactionDate DESC, s.saleId DESC")
    List<Sale> findFilteredSales(@Param("startDate") LocalDate startDate,
                                 @Param("endDate") LocalDate endDate,
                                 @Param("productId") Long productId);

    @Query("SELECT s.externalTransactionId FROM Sale s WHERE s.externalTransactionId IN :ids")
    Set<String> findExistingExternalTransactionIds(@Param("ids") Set<String> ids);

    @Query("SELECT s.dedupHash FROM Sale s WHERE s.dedupHash IN :hashes")
    Set<String> findExistingDedupHashes(@Param("hashes") Set<String> hashes);

    @Query("SELECT s.transactionDate, SUM(s.quantity) FROM Sale s " +
           "WHERE s.product.productId = :productId " +
           "GROUP BY s.transactionDate ORDER BY s.transactionDate ASC")
    List<Object[]> findDailyQuantityByProduct(@Param("productId") Long productId);

    boolean existsByProduct_ProductId(Long productId);
}
