package com.structify.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "ai_estimations")
public class AIEstimation {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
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

    @Column(name = "land_status", length = 100)
    private String landStatus;

    @Column(name = "timeline_weeks")
    private Integer timelineWeeks;

    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
    }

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

    public String getLandStatus() {
        return landStatus;
    }

    public void setLandStatus(String landStatus) {
        this.landStatus = landStatus;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Transient
    public BigDecimal getBuiltUpArea() {
        if (plotSize == null || floors == null) {
            return BigDecimal.ZERO;
        }
        return plotSize.multiply(BigDecimal.valueOf(floors));
    }

    @Transient
    public String getFormattedEstimatedCost() {
        return formatInrCurrency(estimatedCost);
    }

    @Transient
    public String getFormattedCostSummary() {
        if (estimatedCost == null) {
            return "";
        }
        double val = estimatedCost.doubleValue();
        if (val >= 10_000_000.0) {
            return String.format(Locale.ENGLISH, "₹%.2f Crore", val / 10_000_000.0);
        }
        if (val >= 100_000.0) {
            return String.format(Locale.ENGLISH, "₹%.2f Lakhs", val / 100_000.0);
        }
        return formatInrCurrency(estimatedCost);
    }

    @Transient
    public String getFormattedPlotSize() {
        return formatInrDecimal(plotSize);
    }

    @Transient
    public String getFormattedBuiltUpArea() {
        return formatInrDecimal(getBuiltUpArea());
    }

    public static String formatInrCurrency(BigDecimal amount) {
        if (amount == null) {
            return "₹0";
        }
        BigDecimal rounded = amount.setScale(0, RoundingMode.HALF_UP);
        boolean negative = rounded.signum() < 0;
        String digits = rounded.abs().toPlainString();
        return (negative ? "-₹" : "₹") + groupIndianDigits(digits);
    }

    public static String formatInrDecimal(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        BigDecimal normalized = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        String plain = normalized.toPlainString();
        boolean negative = plain.startsWith("-");
        if (negative) {
            plain = plain.substring(1);
        }
        int dotIdx = plain.indexOf('.');
        String intPart = dotIdx >= 0 ? plain.substring(0, dotIdx) : plain;
        String decPart = dotIdx >= 0 ? plain.substring(dotIdx) : "";
        return (negative ? "-" : "") + groupIndianDigits(intPart) + decPart;
    }

    private static String groupIndianDigits(String digits) {
        int len = digits.length();
        if (len <= 3) {
            return digits;
        }
        StringBuilder sb = new StringBuilder();
        String lastThree = digits.substring(len - 3);
        String rest = digits.substring(0, len - 3);
        int rLen = rest.length();
        for (int i = 0; i < rLen; i++) {
            sb.append(rest.charAt(i));
            int remaining = rLen - 1 - i;
            if (remaining > 0 && remaining % 2 == 0) {
                sb.append(',');
            }
        }
        sb.append(',').append(lastThree);
        return sb.toString();
    }
}
