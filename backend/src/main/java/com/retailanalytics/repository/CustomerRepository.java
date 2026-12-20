package com.retailanalytics.repository;

import com.retailanalytics.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByCustomerCodeIgnoreCase(String customerCode);
    boolean existsByCustomerCodeIgnoreCase(String customerCode);
    List<Customer> findByCustomerCodeIn(Set<String> codes);

    @Query("SELECT DISTINCT c.city FROM Customer c WHERE c.city IS NOT NULL AND c.city <> '' ORDER BY c.city ASC")
    List<String> findAllCities();

    @Query("SELECT c FROM Customer c WHERE " +
           "(:search IS NULL OR LOWER(c.customerName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.customerCode) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.email) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "AND (:city IS NULL OR LOWER(c.city) = LOWER(:city)) " +
           "ORDER BY c.customerId DESC")
    List<Customer> searchAndFilter(@Param("search") String search, @Param("city") String city);
}
