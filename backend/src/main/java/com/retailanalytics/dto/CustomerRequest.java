package com.retailanalytics.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public class CustomerRequest {
    @NotBlank(message = "Customer code is required")
    @Size(max = 64)
    private String customerCode;

    @NotBlank(message = "Customer name is required")
    @Size(max = 150)
    private String customerName;

    @Email(message = "Invalid email address")
    @Size(max = 180)
    private String email;

    @Size(max = 30)
    private String phoneNumber;

    @Size(max = 100)
    private String city;

    private LocalDate registrationDate;

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public LocalDate getRegistrationDate() { return registrationDate; }
    public void setRegistrationDate(LocalDate registrationDate) { this.registrationDate = registrationDate; }
}
