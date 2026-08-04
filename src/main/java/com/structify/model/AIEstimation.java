package com.structify.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_estimations")
public class AIEstimation {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "location", nullable = false)
    private String location;

    @Column(name = "plot_size", nullable = false, precision = 10, scale = 2)
    private BigDecimal plotSize;

    @Column(name = "floors", nullable = false)
    private Integer floors;

    @Column(name = "construction_type", nullable = false, length = 100)
    private String constructionType;

    @Column(name = "material_quality", nullable = false, length = 100)
    private String materialQuality;

    @Column(name = "estimated_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal estimatedCost;

    @Column(name = "material_breakdown", columnDefinition = "TEXT")
    private String materialBreakdown;

    @Column(name = "labour_breakdown", columnDefinition = "TEXT")
    private String labourBreakdown;

    @Column(name = "timeline_weeks")
    private Integer timelineWeeks;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public AIEstimation() {}

    public AIEstimation(User user, String location, BigDecimal plotSize, Integer floors, String constructionType, String materialQuality, BigDecimal estimatedCost, String materialBreakdown, String labourBreakdown, Integer timelineWeeks) {
        this.user = user;
        this.location = location;
        this.plotSize = plotSize;
        this.floors = floors;
        this.constructionType = constructionType;
        this.materialQuality = materialQuality;
        this.estimatedCost = estimatedCost;
        this.materialBreakdown = materialBreakdown;
        this.labourBreakdown = labourBreakdown;
        this.timelineWeeks = timelineWeeks;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public BigDecimal getPlotSize() {
        return plotSize;
    }

    public void setPlotSize(BigDecimal plotSize) {
        this.plotSize = plotSize;
    }

    public Integer getFloors() {
        return floors;
    }

    public void setFloors(Integer floors) {
        this.floors = floors;
    }

    public String getConstructionType() {
        return constructionType;
    }

    public void setConstructionType(String constructionType) {
        this.constructionType = constructionType;
    }

    public String getMaterialQuality() {
        return materialQuality;
    }

    public void setMaterialQuality(String materialQuality) {
        this.materialQuality = materialQuality;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public void setEstimatedCost(BigDecimal estimatedCost) {
        this.estimatedCost = estimatedCost;
    }

    public String getMaterialBreakdown() {
        return materialBreakdown;
    }

    public void setMaterialBreakdown(String materialBreakdown) {
        this.materialBreakdown = materialBreakdown;
    }

    public String getLabourBreakdown() {
        return labourBreakdown;
    }

    public void setLabourBreakdown(String labourBreakdown) {
        this.labourBreakdown = labourBreakdown;
    }

    public Integer getTimelineWeeks() {
        return timelineWeeks;
    }

    public void setTimelineWeeks(Integer timelineWeeks) {
        this.timelineWeeks = timelineWeeks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
