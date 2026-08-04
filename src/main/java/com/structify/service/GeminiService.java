package com.structify.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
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

    @Value("${google.gemini.api-key:your-gemini-key}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AIEstimation generateEstimation(User user, String location, BigDecimal plotSize, Integer floors,
            String constructionType, String materialQuality, String landStatus) {
        // If API key is not configured, fall back to a simple, moderate cost model
        // instantly.
        if (apiKey == null || apiKey.trim().isEmpty() || apiKey.equals("your-gemini-key")) {
            logger.info("Using simplified local cost model (no active Gemini API key configured).");
            return calculateLocalFallback(user, location, plotSize, floors, constructionType, materialQuality,
                    landStatus);
        }

        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                + apiKey;

        // Simple, realistic prompt letting the AI determine the best market-accurate
        // pricing in Indian Rupees (INR)
        String prompt = "You are a professional construction cost estimator. Provide a realistic, approximate construction cost estimate in Indian Rupees (INR) based on these parameters:\n"
                + "- Location: " + location + "\n"
                + "- Plot size: " + plotSize + " sq ft\n"
                + "- Number of floors: " + floors + "\n"
                + "- Construction type: " + constructionType + "\n"
                + "- Material quality tier: " + materialQuality + "\n"
                + "- Land status: " + landStatus + "\n\n"
                + "Based on these parameters, please calculate a realistic overall budget in Indian Rupees (INR). "
                + "If the Land Status is 'Needs to Buy Land', you MUST calculate the land cost as exactly " + plotSize
                + " sq ft multiplied by ₹5,000 per sq ft (which equals ₹" + (plotSize.doubleValue() * 5000.0)
                + "), and add this land cost to the building construction cost (standard, premium, or ultra luxury). "
                + "Provide a material breakdown, a labor breakdown, and completion timeline.\n\n"
                + "Return the result strictly as a valid JSON object matching the following structure (do not include markdown block formatting, just the raw JSON text):\n"
                + "{\n"
                + "  \"estimatedCost\": [overall budget value as a number/double in Indian Rupees (INR)],\n"
                + "  \"materialBreakdown\": \"[Bullet points of material items and costs, using the Indian Rupee symbol ₹ and Lakhs, e.g. Concrete: ₹15 Lakhs]\",\n"
                + "  \"labourBreakdown\": \"[Bullet points of labor items and costs, using the Indian Rupee symbol ₹ and Lakhs, e.g. Masonry: ₹10 Lakhs]\",\n"
                + "  \"timelineWeeks\": [total estimated weeks as an integer]\n"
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

            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(body, headers);
            ResponseEntity<String> responseEntity = restTemplate.postForEntity(url, requestEntity, String.class);

            if (responseEntity.getStatusCode().is2xxSuccessful() && responseEntity.getBody() != null) {
                String responseBody = responseEntity.getBody();
                JsonNode root = objectMapper.readTree(responseBody);
                JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");

                if (!textNode.isMissingNode()) {
                    String cleanJson = textNode.asText().trim();
                    if (cleanJson.startsWith("```")) {
                        cleanJson = cleanJson.substring(cleanJson.indexOf("\n") + 1);
                        if (cleanJson.endsWith("```")) {
                            cleanJson = cleanJson.substring(0, cleanJson.lastIndexOf("```"));
                        }
                        cleanJson = cleanJson.trim();
                    }

                    JsonNode parsedResult = objectMapper.readTree(cleanJson);
                    BigDecimal estimatedCost = new BigDecimal(parsedResult.path("estimatedCost").asDouble(2500000.00));
                    String materialBreakdown = parsedResult.path("materialBreakdown").asText("Material costs details.");
                    String labourBreakdown = parsedResult.path("labourBreakdown").asText("Labor costs details.");
                    int timelineWeeks = parsedResult.path("timelineWeeks").asInt(24);

                    logger.info("Successfully fetched estimation from Gemini API.");
                    return new AIEstimation(user, location, plotSize, floors, constructionType, materialQuality,
                            estimatedCost, materialBreakdown, labourBreakdown, timelineWeeks);
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to contact Gemini API. Using fallback estimation. Error: {}", e.getMessage());
        }

        return calculateLocalFallback(user, location, plotSize, floors, constructionType, materialQuality, landStatus);
    }

    private AIEstimation calculateLocalFallback(User user, String location, BigDecimal plotSize, Integer floors,
            String constructionType, String materialQuality, String landStatus) {
        String curSym = "₹";

        // Moderate, realistic rates in Rupees (INR)
        double baseRate;
        switch (materialQuality != null ? materialQuality.toLowerCase() : "") {
            case "standard":
                baseRate = 1800.00;
                break;
            case "premium":
                baseRate = 2200.00;
                break;
            case "ultra-luxury":
                baseRate = 3500.00;
                break;
            default:
                baseRate = 1800.00;
        }

        double totalGLA = plotSize.doubleValue() * floors;
        double baseCost = totalGLA * baseRate;

        // Land Acquisition cost: plot size * ₹5,000 per sq ft
        double landCost = 0.00;
        if ("Needs to Buy Land".equalsIgnoreCase(landStatus)) {
            landCost = plotSize.doubleValue() * 5000.00;
        }

        double totalCostVal = baseCost + landCost;
        BigDecimal estimatedCost = BigDecimal.valueOf(totalCostVal).setScale(2, RoundingMode.HALF_UP);

        BigDecimal materialsVal = BigDecimal.valueOf(baseCost * 0.60).setScale(0, RoundingMode.HALF_UP);
        BigDecimal labourVal = BigDecimal.valueOf(baseCost * 0.40).setScale(0, RoundingMode.HALF_UP);

        String materialBreakdown = String.format(
                "* Concrete & Steel Foundation: %s%s\n" +
                        "* Framing & Masonry: %s%s\n" +
                        "* Windows, Doors & Finishes: %s%s",
                curSym, formatValue(materialsVal.multiply(BigDecimal.valueOf(0.4))),
                curSym, formatValue(materialsVal.multiply(BigDecimal.valueOf(0.3))),
                curSym, formatValue(materialsVal.multiply(BigDecimal.valueOf(0.3))));

        String labourBreakdown = String.format(
                "* Site Preparation & Setup: %s%s\n" +
                        "* Structural framing work: %s%s\n" +
                        "* Plumbing, mechanical & electrical: %s%s",
                curSym, formatValue(labourVal.multiply(BigDecimal.valueOf(0.3))),
                curSym, formatValue(labourVal.multiply(BigDecimal.valueOf(0.4))),
                curSym, formatValue(labourVal.multiply(BigDecimal.valueOf(0.3))));

        int timelineWeeks = (int) (10 + (plotSize.doubleValue() / 200.0) + (floors * 3));

        return new AIEstimation(user, location, plotSize, floors, constructionType, materialQuality, estimatedCost,
                materialBreakdown, labourBreakdown, timelineWeeks);
    }

    private String formatValue(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.valueOf(100000)) >= 0) {
            BigDecimal lakhs = amount.divide(BigDecimal.valueOf(100000), 2, RoundingMode.HALF_UP);
            return lakhs.toString() + " Lakhs";
        } else if (amount.compareTo(BigDecimal.valueOf(1000)) >= 0) {
            BigDecimal thousands = amount.divide(BigDecimal.valueOf(1000), 1, RoundingMode.HALF_UP);
            return thousands.toString() + "k";
        }
        return amount.setScale(0, RoundingMode.HALF_UP).toString();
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
        contextBuilder.append("USER: ").append(userMessage).append("\n");
        contextBuilder.append("AI:");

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

            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(body, headers);
            ResponseEntity<String> responseEntity = restTemplate.postForEntity(url, requestEntity, String.class);

            if (responseEntity.getStatusCode().is2xxSuccessful() && responseEntity.getBody() != null) {
                String responseBody = responseEntity.getBody();
                JsonNode root = objectMapper.readTree(responseBody);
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
        if (msg.contains("roof") || msg.contains("ceiling")) {
            return "For roofing in India, standard options include RCC slabs, clay tiles, and corrugated metal sheets. Reinforced Cement Concrete (RCC) is the most durable for residential homes, while clay tiles offer natural thermal insulation. A typical RCC slab roof costs about ₹150 to ₹220 per sq ft.";
        } else if (msg.contains("cement") || msg.contains("concrete") || msg.contains("material")) {
            return "High-quality construction in India utilizes Portland Pozzolana Cement (PPC) or Ordinary Portland Cement (OPC 43/53 grade). Common structural materials include Fe 500D TMT steel bars, fly ash bricks, and M20/M25 concrete mix. Material accounts for roughly 60% of total building costs.";
        } else if (msg.contains("cost") || msg.contains("price") || msg.contains("budget")
                || msg.contains("estimate")) {
            return "Construction costs in India vary by finish category:\n- Standard finishes: ₹1,800 to ₹2,000 per sq ft.\n- Premium finishes: ₹2,200 to ₹2,600 per sq ft.\n- Luxury finishes: ₹3,000+ per sq ft.\nBudgeting should separate material costs (60%) and labor costs (40%).";
        } else if (msg.contains("labor") || msg.contains("labour")) {
            return "Labor costs represent around 35-40% of the overall budget. Daily rates in tier-1 Indian cities average around ₹400-₹500 for helpers and ₹800-₹950 for skilled masons, steel-fixers, and carpenters.";
        } else if (msg.contains("license") || msg.contains("permit") || msg.contains("approval")) {
            return "To construct legally in India, you must secure approvals such as the Building Plan Sanction (from local bodies like DDA, BBMP, or PMC), Land Use Permission (CLU), NOC from Fire/Environment departments, and structural stability certificates.";
        }
        return "Hello! I'm your Structify AI Assistant. You can ask me any questions about Indian construction materials, building costs, timeline estimations, or local structural permit requirements. How can I help you today?";
    }
}
