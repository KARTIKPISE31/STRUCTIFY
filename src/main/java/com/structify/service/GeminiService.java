package com.structify.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.structify.model.AIEstimation;
import com.structify.model.User;

@Service
public class GeminiService {

    private static final Logger logger = LoggerFactory.getLogger(GeminiService.class);

    @Value("${google.gemini.api-key:}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private record CityRates(double constructionMultiplier, double landRatePerSqFt, String tierLabel) {}
    private record CityRule(List<String> keywords, CityRates rates) {}

    public record TaskPhase(
            String graphLabel,
            String detailTitle,
            String details,
            int percentage,
            BigDecimal amount,
            String formattedAmount,
            int barWidthPercent,
            String colorHex,
            String iconClass
    ) {}

    public record TaskBreakdownSummary(
            BigDecimal buildingCost,
            BigDecimal landCost,
            String formattedBuildingCost,
            String formattedLandCost,
            BigDecimal effectiveRatePerSqFt,
            String formattedEffectiveRate,
            String cityTierLabel,
            boolean includesLand,
            List<TaskPhase> phases
    ) {}

    private static final List<CityRule> CITY_RULES = List.of(
            new CityRule(List.of("mumbai", "navi mumbai", "thane"), new CityRates(1.28, 14000.0, "Mumbai Metro Tier")),
            new CityRule(List.of("delhi", "gurgaon", "gurugram", "noida", "ncr"), new CityRates(1.20, 9500.0, "Delhi-NCR Metro Tier")),
            new CityRule(List.of("bangalore", "bengaluru"), new CityRates(1.16, 8000.0, "Bengaluru Metro Tier")),
            new CityRule(List.of("hyderabad"), new CityRates(1.08, 6200.0, "Hyderabad Metro Tier")),
            new CityRule(List.of("pune"), new CityRates(1.08, 6500.0, "Pune Metro Tier")),
            new CityRule(List.of("chennai"), new CityRates(1.06, 6000.0, "Chennai Metro Tier")),
            new CityRule(List.of("kochi", "ernakulam", "trivandrum", "thiruvananthapuram"), new CityRates(1.05, 4500.0, "Kerala Metro Tier")),
            new CityRule(List.of("chandigarh", "mohali"), new CityRates(1.06, 6000.0, "Chandigarh Tier")),
            new CityRule(List.of("kolkata"), new CityRates(1.03, 5200.0, "Kolkata Metro Tier")),
            new CityRule(List.of("ahmedabad", "vadodara", "surat"), new CityRates(1.02, 4600.0, "Gujarat Tier")),
            new CityRule(List.of("visakhapatnam", "vizag", "vijayawada"), new CityRates(0.98, 4000.0, "Andhra Tier")),
            new CityRule(List.of("mysuru", "mysore", "coimbatore", "madurai", "mangalore", "mangaluru"), new CityRates(0.96, 3600.0, "South Tier-2 City Rate")),
            new CityRule(List.of("jaipur", "indore", "nagpur", "lucknow", "bhopal", "bhubaneswar", "patna"), new CityRates(0.95, 3500.0, "Tier-2 City Rate"))
    );

    public AIEstimation generateEstimation(User user, String location, BigDecimal plotSize, Integer floors,
            String constructionType, String materialQuality, String landStatus) {

        if (plotSize == null || plotSize.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Plot size must be greater than 0 sq ft.");
        }
        if (floors == null || floors < 1 || floors > 100) {
            throw new IllegalArgumentException("Number of floors must be between 1 and 100.");
        }

        // Always compute the exact deterministic Indian market baseline first.
        // This guarantees 100% consistent arithmetic and protects against API outages/hallucinations.
        AIEstimation baseline = calculateAccurateIndianEstimate(
                user, location, plotSize, floors, constructionType, materialQuality, landStatus);

        if (apiKey == null || apiKey.trim().isEmpty() || apiKey.equals("your-gemini-key")) {
            logger.info("Using exact Indian market cost model (no active Gemini API key configured).");
            return baseline;
        }

        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                + apiKey;

        String prompt = "You are a senior Indian civil engineering cost estimator. Provide concise site-specific material & execution advice WITHOUT altering or inventing any total ₹ figures (the exact INR budget is already calculated):\n"
                + "- Location: " + location + "\n"
                + "- Plot size: " + plotSize + " sq ft\n"
                + "- Floors: " + floors + " (Total built-up area: " + plotSize.multiply(BigDecimal.valueOf(floors)) + " sq ft)\n"
                + "- Construction type: " + constructionType + "\n"
                + "- Material tier: " + materialQuality + "\n"
                + "- Land status: " + landStatus + "\n"
                + "- Exact total budget (INR): " + formatInr(baseline.getEstimatedCost()) + "\n"
                + "- Exact timeline (weeks): " + baseline.getTimelineWeeks() + "\n\n"
                + "Return strictly raw JSON (no markdown fences):\n"
                + "{\n"
                + "  \"materialBreakdown\": \"2-3 concise bullet lines starting with • on grade/brand specs for this city & tier\",\n"
                + "  \"labourBreakdown\": \"2-3 concise bullet lines starting with • on crew scheduling, curing & quality checks\"\n"
                + "}";

        try {
            Map<String, Object> part = new HashMap<>();
            part.put("text", prompt);
            Map<String, Object> content = new HashMap<>();
            content.put("parts", new Object[] { part });
            Map<String, Object> body = new HashMap<>();
            body.put("contents", new Object[] { content });

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<String> responseEntity = restTemplate.postForEntity(
                    url, new HttpEntity<>(body, headers), String.class);

            if (responseEntity.getStatusCode().is2xxSuccessful() && responseEntity.getBody() != null) {
                JsonNode root = objectMapper.readTree(responseEntity.getBody());
                JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
                if (!textNode.isMissingNode()) {
                    String cleanJson = stripMarkdownFences(textNode.asText());
                    JsonNode parsed = objectMapper.readTree(cleanJson);
                    String matNotes = parsed.path("materialBreakdown").asText("").trim();
                    String labNotes = parsed.path("labourBreakdown").asText("").trim();
                    if (!matNotes.isEmpty()) {
                        baseline.setMaterialBreakdown(baseline.getMaterialBreakdown() + "\n\nAI Engineering Notes:\n" + matNotes);
                    }
                    if (!labNotes.isEmpty()) {
                        baseline.setLabourBreakdown(baseline.getLabourBreakdown() + "\n\nAI Execution Notes:\n" + labNotes);
                    }
                    logger.info("Successfully enriched estimation with Gemini API insights.");
                }
            }
        } catch (Exception e) {
            logger.warn("Gemini API unavailable; returning exact deterministic estimate. Error: {}", e.getMessage());
        }

        return baseline;
    }

    public AIEstimation calculateAccurateIndianEstimate(User user, String location, BigDecimal plotSize,
            Integer floors, String constructionType, String materialQuality, String landStatus) {

        CityRates cityRates = resolveCityRates(location);
        double baseRatePerSqFt = resolveBaseQualityRate(materialQuality);
        double typeMultiplier = resolveConstructionTypeMultiplier(constructionType);

        // Rounded effective rate per sq ft of built-up area
        BigDecimal effectiveRate = BigDecimal.valueOf(baseRatePerSqFt * typeMultiplier * cityRates.constructionMultiplier())
                .setScale(0, RoundingMode.HALF_UP);

        BigDecimal totalBuiltUpArea = plotSize.multiply(BigDecimal.valueOf(floors)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal buildingCost = totalBuiltUpArea.multiply(effectiveRate).setScale(0, RoundingMode.HALF_UP);

        // Land acquisition cost (only if user needs to buy land)
        boolean needsLand = landStatus != null && landStatus.toLowerCase().contains("buy");
        BigDecimal landCost = needsLand
                ? plotSize.multiply(BigDecimal.valueOf(cityRates.landRatePerSqFt())).setScale(0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal grandTotal = buildingCost.add(landCost).setScale(2, RoundingMode.HALF_UP);

        List<TaskPhase> phases = computeTaskPhases(buildingCost, floors, constructionType, materialQuality);

        StringBuilder phaseText = new StringBuilder();
        phaseText.append(String.format("Built-Up Area: %s sq ft (%s sq ft × %d floor%s)\n",
                formatInrNumber(totalBuiltUpArea), formatInrNumber(plotSize), floors, floors > 1 ? "s" : ""));
        phaseText.append(String.format("Rate Basis (%s, %s): %s / sq ft\n",
                cityRates.tierLabel(), constructionType, formatInr(effectiveRate)));
        for (TaskPhase phase : phases) {
            phaseText.append(String.format("• %s (%d%%): %s\n",
                    phase.detailTitle(), phase.percentage(), phase.formattedAmount()));
        }
        phaseText.append(String.format("Total Building Construction Cost: %s", formatInr(buildingCost)));

        if (needsLand) {
            phaseText.append(String.format("\n\nLand Acquisition Estimate:\n• %s sq ft × %s / sq ft (%s avg): %s",
                    formatInrNumber(plotSize),
                    formatInr(BigDecimal.valueOf(cityRates.landRatePerSqFt())),
                    location,
                    formatInr(landCost)));
        }

        StringBuilder execText = new StringBuilder();
        execText.append("Phase allocation varies dynamically by construction method, floor count, material tier, contractor & equipment hire, and regional site conditions (never a fixed split).\n\n");
        execText.append(String.format("Building Construction Total: %s", formatInr(buildingCost)));
        if (needsLand) {
            execText.append(String.format("\nLand Acquisition Total: %s\nGrand Total: %s",
                    formatInr(landCost), formatInr(grandTotal)));
        }

        // Realistic construction timeline in weeks
        double rawWeeks = 10.0 + (totalBuiltUpArea.doubleValue() / 360.0) + (floors * 3.0);
        if (constructionType != null) {
            String typeLower = constructionType.trim().toLowerCase();
            if (typeLower.contains("commercial")) {
                rawWeeks *= 1.15;
            } else if (typeLower.contains("steel")) {
                rawWeeks *= 0.85;
            }
        }
        int timelineWeeks = Math.max(12, Math.min(200, (int) Math.round(rawWeeks)));

        AIEstimation estimation = new AIEstimation(
                user, location.trim(), plotSize, floors, constructionType, materialQuality,
                grandTotal, phaseText.toString(), execText.toString(), timelineWeeks);
        estimation.setLandStatus(needsLand ? "Needs to Buy Land" : "Already Own Land");
        return estimation;
    }

    /**
     * Reconstructs the exact task-wise phase breakdown for any estimation (new or loaded from history).
     */
    public TaskBreakdownSummary resolveTaskBreakdown(AIEstimation estimation) {
        if (estimation == null || estimation.getPlotSize() == null || estimation.getFloors() == null) {
            return new TaskBreakdownSummary(BigDecimal.ZERO, BigDecimal.ZERO, "₹0", "₹0",
                    BigDecimal.ZERO, "₹0", "Standard India Rate", false, List.of());
        }

        CityRates cityRates = resolveCityRates(estimation.getLocation());
        double baseRatePerSqFt = resolveBaseQualityRate(estimation.getMaterialQuality());
        double typeMultiplier = resolveConstructionTypeMultiplier(estimation.getConstructionType());

        BigDecimal effectiveRate = BigDecimal.valueOf(baseRatePerSqFt * typeMultiplier * cityRates.constructionMultiplier())
                .setScale(0, RoundingMode.HALF_UP);
        BigDecimal totalBuiltUpArea = estimation.getPlotSize()
                .multiply(BigDecimal.valueOf(estimation.getFloors()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal buildingCost = totalBuiltUpArea.multiply(effectiveRate).setScale(0, RoundingMode.HALF_UP);

        boolean needsLand = estimation.getLandStatus() != null
                && estimation.getLandStatus().toLowerCase().contains("buy");
        BigDecimal landCost = BigDecimal.ZERO;
        if (needsLand) {
            if (estimation.getEstimatedCost() != null && estimation.getEstimatedCost().compareTo(buildingCost) > 0) {
                landCost = estimation.getEstimatedCost().subtract(buildingCost).setScale(0, RoundingMode.HALF_UP);
            } else {
                landCost = estimation.getPlotSize()
                        .multiply(BigDecimal.valueOf(cityRates.landRatePerSqFt()))
                        .setScale(0, RoundingMode.HALF_UP);
            }
        } else if (estimation.getEstimatedCost() != null) {
            buildingCost = estimation.getEstimatedCost().setScale(0, RoundingMode.HALF_UP);
        }

        List<TaskPhase> phases = computeTaskPhases(
                buildingCost, estimation.getFloors(), estimation.getConstructionType(), estimation.getMaterialQuality());

        return new TaskBreakdownSummary(
                buildingCost,
                landCost,
                formatInr(buildingCost),
                formatInr(landCost),
                effectiveRate,
                formatInr(effectiveRate),
                cityRates.tierLabel(),
                needsLand,
                phases
        );
    }

    private List<TaskPhase> computeTaskPhases(
            BigDecimal buildingCost, Integer floors, String constructionType, String materialQuality) {

        int[] weights = resolveDynamicPhaseWeights(floors, constructionType, materialQuality);

        String typeLower = constructionType != null ? constructionType.trim().toLowerCase() : "";
        boolean isSteel = typeLower.contains("steel");
        boolean isCommercial = typeLower.contains("commercial");

        String[] graphLabels = {
                "Foundation & Excavation",
                isSteel ? "Steel Structural Framework" : "RCC Structural Framework (Steel, Concrete)",
                isSteel ? "Walls, Cladding & Plastering" : "Brickwork, Masonry & Plastering",
                isCommercial ? "HVAC, Plumbing, Electrical & MEP" : "Plumbing, Electrical & MEP Services",
                "Flooring & Tiling",
                isCommercial ? "Glazing, Doors & Carpentry" : "Doors, Windows & Carpentry",
                "Painting, Finishing & Handover"
        };

        String[] detailTitles = {
                "Foundation & Substructure",
                isSteel ? "Steel Structural Work" : "RCC Structural Work",
                isSteel ? "Walls, Partitions & Cladding" : "Brickwork, Masonry & Plastering",
                isCommercial ? "HVAC, Plumbing & MEP" : "Plumbing, Electrical & MEP",
                "Flooring & Tile Work",
                isCommercial ? "Glazing, Doors & Fixtures" : "Doors, Windows & Carpentry",
                "Painting & Finishing"
        };

        String[] detailSubs = {
                "Site prep, footings, excavation",
                isSteel ? "Structural steel sections, bolts, decking" : "Steel bars, concrete, framework, columns",
                isSteel ? "Light-gauge partitions, AAC blocks, plastering" : "Walls, partitions, plastering",
                isCommercial ? "Chillers/ducting, wiring, fire & plumbing" : "Wiring, pipes, fittings, fixtures",
                "Flooring, bathroom tiling",
                "Frames, windows, doors, hardware",
                "Interior/exterior paint, finishing, cleanup"
        };

        String[] colors = {
                "#10b981", // Emerald Teal
                "#2563eb", // Royal Blue
                "#f59e0b", // Amber
                "#9333ea", // Purple
                "#f97316", // Coral Orange
                "#06b6d4", // Cyan
                "#22c55e"  // Green
        };

        String[] icons = {
                "bi-layers-half",
                "bi-hammer",
                "bi-bricks",
                "bi-wrench-adjustable",
                "bi-grid-3x3-gap-fill",
                "bi-door-open-fill",
                "bi-paint-bucket"
        };

        int maxWeight = 1;
        for (int w : weights) {
            if (w > maxWeight) maxWeight = w;
        }

        List<TaskPhase> result = new ArrayList<>(7);
        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 0; i < 7; i++) {
            BigDecimal amount;
            if (i < 6) {
                amount = pct(buildingCost, weights[i] / 100.0);
                allocated = allocated.add(amount);
            } else {
                amount = buildingCost.subtract(allocated);
            }
            int barWidth = Math.max(18, (int) Math.round((weights[i] * 100.0) / maxWeight));
            result.add(new TaskPhase(
                    graphLabels[i],
                    detailTitles[i],
                    detailSubs[i],
                    weights[i],
                    amount,
                    formatInr(amount),
                    barWidth,
                    colors[i],
                    icons[i]
            ));
        }
        return result;
    }

    /**
     * Phase shares vary by construction method, floor count, and material tier (always summing to 100%).
     */
    private int[] resolveDynamicPhaseWeights(Integer floors, String constructionType, String materialQuality) {
        String t = constructionType != null ? constructionType.trim().toLowerCase() : "";
        String q = materialQuality != null ? materialQuality.trim().toLowerCase() : "";
        int f = floors != null ? floors : 1;

        int[] w;
        if (t.contains("steel")) {
            w = new int[]{11, 29, 12, 19, 11, 9, 9};
        } else if (t.contains("commercial")) {
            w = new int[]{12, 24, 14, 23, 10, 9, 8};
        } else if (t.contains("concrete")) {
            w = new int[]{13, 26, 14, 18, 11, 9, 9};
        } else {
            // Residential Standard 1-floor baseline: 12, 23, 17, 18, 11, 9, 10
            w = new int[]{12, 23, 17, 18, 11, 9, 10};
        }

        // Multi-floor builds shift slightly toward substructure & vertical framework
        if (f >= 4) {
            w[0] += 2; w[1] += 3; w[2] -= 2; w[4] -= 1; w[5] -= 1; w[6] -= 1;
        } else if (f >= 2) {
            w[0] += 1; w[1] += 2; w[2] -= 1; w[4] -= 1; w[6] -= 1;
        }

        // Higher finish tiers allocate more budget to flooring, carpentry & MEP fittings
        if (q.contains("ultra") || q.contains("luxury")) {
            w[4] += 2; w[5] += 2; w[3] += 1; w[1] -= 2; w[2] -= 3;
        } else if (q.contains("premium")) {
            w[4] += 1; w[5] += 1; w[2] -= 2;
        }

        return w;
    }

    private double resolveBaseQualityRate(String materialQuality) {
        String q = materialQuality != null ? materialQuality.trim().toLowerCase() : "";
        return switch (q) {
            case "premium" -> 2450.0;
            case "ultra-luxury", "ultra luxury", "luxury" -> 3600.0;
            default -> 1850.0; // Standard
        };
    }

    private double resolveConstructionTypeMultiplier(String constructionType) {
        String t = constructionType != null ? constructionType.trim().toLowerCase() : "";
        if (t.contains("commercial")) return 1.18;
        if (t.contains("steel")) return 1.10;
        if (t.contains("concrete")) return 1.06;
        return 1.00; // Residential
    }

    private CityRates resolveCityRates(String location) {
        String loc = location != null ? location.trim().toLowerCase() : "";
        for (CityRule rule : CITY_RULES) {
            for (String keyword : rule.keywords()) {
                if (loc.contains(keyword)) {
                    return rule.rates();
                }
            }
        }
        return new CityRates(1.00, 4500.0, "Standard India Rate");
    }

    private BigDecimal pct(BigDecimal total, double fraction) {
        return total.multiply(BigDecimal.valueOf(fraction)).setScale(0, RoundingMode.HALF_UP);
    }

    private String formatInr(BigDecimal amount) {
        return AIEstimation.formatInrCurrency(amount);
    }

    private String formatInrNumber(BigDecimal amount) {
        return AIEstimation.formatInrDecimal(amount);
    }

    private String stripMarkdownFences(String raw) {
        String clean = raw != null ? raw.trim() : "";
        if (clean.startsWith("```")) {
            int firstNewline = clean.indexOf('\n');
            if (firstNewline >= 0) {
                clean = clean.substring(firstNewline + 1);
            }
            int lastFence = clean.lastIndexOf("```");
            if (lastFence >= 0) {
                clean = clean.substring(0, lastFence);
            }
        }
        return clean.trim();
    }

    public String generateChatResponse(java.util.List<com.structify.model.ChatHistory> history, String userMessage) {
        if (apiKey == null || apiKey.trim().isEmpty() || apiKey.equals("your-gemini-key")) {
            return getLocalFallbackChatResponse(userMessage);
        }

        StringBuilder contextBuilder = new StringBuilder();
        contextBuilder.append(
                "You are 'Structify AI Assistant', a helpful construction and architectural estimation expert. ");
        contextBuilder.append(
                "Answer the user's question clearly, professionally, and concisely in Indian Rupees (INR) and Lakhs/Crores if budgeting. Keep formatting clean with bullet points where necessary.\n\n");

        int startIndex = Math.max(0, history.size() - 10);
        for (int i = startIndex; i < history.size(); i++) {
            com.structify.model.ChatHistory chat = history.get(i);
            contextBuilder.append(chat.getSender()).append(": ").append(chat.getMessage()).append("\n");
        }
        contextBuilder.append("USER: ").append(userMessage).append("\nAI:");

        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                + apiKey;

        try {
            Map<String, Object> part = new HashMap<>();
            part.put("text", contextBuilder.toString());
            Map<String, Object> content = new HashMap<>();
            content.put("parts", new Object[] { part });
            Map<String, Object> body = new HashMap<>();
            body.put("contents", new Object[] { content });

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<String> responseEntity = restTemplate.postForEntity(
                    url, new HttpEntity<>(body, headers), String.class);

            if (responseEntity.getStatusCode().is2xxSuccessful() && responseEntity.getBody() != null) {
                JsonNode root = objectMapper.readTree(responseEntity.getBody());
                JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
                if (!textNode.isMissingNode()) {
                    return textNode.asText().trim();
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to contact Gemini API for chat. Using fallback. Error: {}", e.getMessage());
        }

        return getLocalFallbackChatResponse(userMessage);
    }

    private String getLocalFallbackChatResponse(String message) {
        String msg = message.toLowerCase();
        if (msg.contains("roof") || msg.contains("ceiling") || msg.contains("slab")) {
            return "For roofing in India, Reinforced Cement Concrete (RCC) slabs are the most durable option for residential homes:\n\n"
                    + "• RCC Slab (M20/M25 mix): ₹170 to ₹240 per sq ft (material + shuttering + labour).\n"
                    + "• Clay/Terracotta Tiles: ₹120 to ₹180 per sq ft — great natural thermal insulation.\n"
                    + "• Corrugated Metal Sheets: ₹90 to ₹140 per sq ft — best for warehouses or sheds.\n\n"
                    + "Tip: Always plan at least 28 days of proper water curing for an RCC roof slab to achieve full structural strength.";
        } else if (msg.contains("cement") || msg.contains("concrete") || msg.contains("opc") || msg.contains("ppc") || msg.contains("material")) {
            return "Choosing the right cement & core structural materials in India:\n\n"
                    + "• OPC (43/53 Grade): Faster initial strength — ideal for columns, beams, and high-load RCC slabs.\n"
                    + "• PPC (Portland Pozzolana Cement): Better long-term durability and lower heat of hydration — great for foundations, plastering, and brickwork.\n"
                    + "• Steel: Use Fe 500D TMT bars for superior earthquake ductility.\n"
                    + "• Concrete Mix: M20 (1:1.5:3) or M25 (1:1:2) for structural members.\n\n"
                    + "Actual material vs. contractor shares vary by design, equipment rentals, and finish grade.";
        } else if (msg.contains("cost") || msg.contains("price") || msg.contains("budget") || msg.contains("estimate")) {
            return "Current Indian residential construction benchmarks (built-up area):\n\n"
                    + "• Standard Finish: ~₹1,850 per sq ft (reliable ceramic tiles, standard fittings)\n"
                    + "• Premium Finish: ~₹2,450 per sq ft (vitrified/granite flooring, branded MEP)\n"
                    + "• Ultra-Luxury Finish: ~₹3,600+ per sq ft (Italian marble, custom interiors, automation)\n\n"
                    + "Typical city adjustments: Mumbai (+28%), Delhi-NCR (+20%), Bengaluru (+16%), Chennai (+6%), Hyderabad/Pune (+8%).\n"
                    + "Use the Structify AI Cost Estimator for an exact itemized INR breakdown including land cost!";
        } else if (msg.contains("labor") || msg.contains("labour") || msg.contains("mason")) {
            return "Labour & contractor execution costs vary depending on floor height, structural complexity, machinery hire, and region. Typical daily Indian metro rates:\n\n"
                    + "• Skilled Mason / Barbender / Carpenter: ₹850 – ₹1,050 per day\n"
                    + "• Electrician / Plumber: ₹900 – ₹1,200 per day\n"
                    + "• Helper / Unskilled Labour: ₹480 – ₹600 per day\n\n"
                    + "For turnkey contracts, confirm payment milestones tied to foundation, lintel, roof slab, and finishing completion.";
        } else if (msg.contains("license") || msg.contains("permit") || msg.contains("approval") || msg.contains("document")) {
            return "Key approvals required before constructing legally in India:\n\n"
                    + "• Land Title Deed, Encumbrance Certificate (EC) & latest Property Tax receipt\n"
                    + "• Building Plan Sanction from local municipal body (e.g., BBMP, CMDA, BMC, GHMC, PMC)\n"
                    + "• Structural Stability Certificate from a licensed structural engineer\n"
                    + "• Soil Test Report (recommended for G+2 and above)\n"
                    + "• Fire / Environment NOC (for large commercial or multi-story buildings)";
        }
        return "Hello! I'm your Structify AI Assistant. Ask me anything about:\n\n"
                + "• Construction budgets & per-sq-ft rates across Indian cities\n"
                + "• Cement (OPC vs PPC), TMT steel & RCC roofing comparisons\n"
                + "• Mason & contractor daily labour rates\n"
                + "• Municipal permits, approvals & build timelines\n\n"
                + "What would you like to plan today?";
    }
}
