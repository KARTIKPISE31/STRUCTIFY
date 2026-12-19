package com.structify.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class BuilderRegistrationDto {

    @NotBlank(message = "Email is required")
    @Email(message = "Please enter a valid email address")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters long")
    private String password;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;

    @NotBlank(message = "Company / business name is required")
    private String companyName;

    @NotBlank(message = "License number is required")
    private String licenseNumber;

    @NotNull(message = "Years of experience is required")
    @Min(value = 0, message = "Experience years cannot be negative")
    private Integer experienceYears;

    @NotBlank(message = "Specialization is required")
    private String specialization;

    @NotBlank(message = "Contact phone number is required")
    private String contactNumber;

    @NotBlank(message = "Business location is required")
    private String location;

    private BigDecimal budgetRangeMin = BigDecimal.ZERO;
    private BigDecimal budgetRangeMax = BigDecimal.ZERO;
    private String bio;

    public BuilderRegistrationDto() {}

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    // Backwards-compatible aliases for businessName / phone / address
    public String getBusinessName() {
        return companyName;
    }

    public void setBusinessName(String businessName) {
        this.companyName = businessName;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    public Integer getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(Integer experienceYears) {
        this.experienceYears = experienceYears;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getPhone() {
        return contactNumber;
    }

    public void setPhone(String phone) {
        this.contactNumber = phone;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getAddress() {
        return location;
    }

    public void setAddress(String address) {
        this.location = address;
    }

    public BigDecimal getBudgetRangeMin() {
        return budgetRangeMin;
    }

    public void setBudgetRangeMin(BigDecimal budgetRangeMin) {
        this.budgetRangeMin = budgetRangeMin;
    }

    public BigDecimal getBudgetRangeMax() {
        return budgetRangeMax;
    }

    public void setBudgetRangeMax(BigDecimal budgetRangeMax) {
        this.budgetRangeMax = budgetRangeMax;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public boolean passwordsMatch() {
        return this.password != null && this.password.equals(this.confirmPassword);
    }
}
