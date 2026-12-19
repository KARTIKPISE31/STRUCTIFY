package com.structify.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;

public class ProjectDto {

    @NotBlank(message = "Project title is required")
    private String title;

    private String description;

    @NotNull(message = "Budget is required")
    @PositiveOrZero(message = "Budget must be zero or a positive amount")
    private BigDecimal budget;

    @NotBlank(message = "Location is required")
    private String location;

    @NotNull(message = "Completed date is required")
    private LocalDate completedDate;

    private String imageUrls; // List of URLs, newline or comma separated

    public ProjectDto() {}

    public ProjectDto(String title, String description, BigDecimal budget, String location, LocalDate completedDate, String imageUrls) {
        this.title = title;
        this.description = description;
        this.budget = budget;
        this.location = location;
        this.completedDate = completedDate;
        this.imageUrls = imageUrls;
    }


    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public void setBudget(BigDecimal budget) {
        this.budget = budget;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public LocalDate getCompletedDate() {
        return completedDate;
    }

    public void setCompletedDate(LocalDate completedDate) {
        this.completedDate = completedDate;
    }

    public String getImageUrls() {
        return imageUrls;
    }

    public void setImageUrls(String imageUrls) {
        this.imageUrls = imageUrls;
    }
}
