package com.retailanalytics.service;

import com.retailanalytics.dto.CustomerRequest;
import com.retailanalytics.entity.Customer;
import com.retailanalytics.exception.BusinessValidationException;
import com.retailanalytics.exception.ResourceNotFoundException;
import com.retailanalytics.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public List<Customer> getAll(String search, String city) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        String c = (city == null || city.isBlank()) ? null : city.trim();
        return customerRepository.searchAndFilter(s, c);
    }

    public Customer getById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + id));
    }

    public List<String> getCities() {
        return customerRepository.findAllCities();
    }

    @Transactional
    public Customer create(CustomerRequest req) {
        String code = req.getCustomerCode().trim().toUpperCase();
        if (customerRepository.existsByCustomerCodeIgnoreCase(code)) {
            throw new BusinessValidationException("Customer with code '" + code + "' already exists.");
        }
        Customer c = new Customer();
        c.setCustomerCode(code);
        c.setCustomerName(req.getCustomerName().trim());
        c.setEmail(req.getEmail() != null ? req.getEmail().trim() : null);
        c.setPhoneNumber(req.getPhoneNumber() != null ? req.getPhoneNumber().trim() : null);
        c.setCity(req.getCity() != null ? req.getCity().trim() : null);
        c.setRegistrationDate(req.getRegistrationDate() != null ? req.getRegistrationDate() : LocalDate.now());
        return customerRepository.save(c);
    }

    @Transactional
    public Customer update(Long id, CustomerRequest req) {
        Customer existing = getById(id);
        String newCode = req.getCustomerCode().trim().toUpperCase();
        if (!existing.getCustomerCode().equalsIgnoreCase(newCode)
                && customerRepository.existsByCustomerCodeIgnoreCase(newCode)) {
            throw new BusinessValidationException("Another customer already uses code '" + newCode + "'.");
        }
        existing.setCustomerCode(newCode);
        existing.setCustomerName(req.getCustomerName().trim());
        existing.setEmail(req.getEmail() != null ? req.getEmail().trim() : null);
        existing.setPhoneNumber(req.getPhoneNumber() != null ? req.getPhoneNumber().trim() : null);
        existing.setCity(req.getCity() != null ? req.getCity().trim() : null);
        if (req.getRegistrationDate() != null) {
            existing.setRegistrationDate(req.getRegistrationDate());
        }
        return customerRepository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        Customer existing = getById(id);
        customerRepository.delete(existing);
    }
}
