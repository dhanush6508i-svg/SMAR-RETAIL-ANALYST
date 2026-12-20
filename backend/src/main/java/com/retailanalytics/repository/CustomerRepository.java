package com.retailanalytics.repository;

import com.retailanalytics.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {
    Optional<Customer> findByCustomerCodeIgnoreCase(String customerCode);
    boolean existsByCustomerCodeIgnoreCase(String customerCode);
    List<Customer> findByCustomerCodeIn(Set<String> codes);

    @Query("SELECT DISTINCT c.city FROM Customer c WHERE c.city IS NOT NULL AND c.city <> '' ORDER BY c.city ASC")
    List<String> findAllCities();

}
