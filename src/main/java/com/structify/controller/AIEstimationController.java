package com.structify.controller;

import com.structify.model.AIEstimation;
import com.structify.model.Builder;
import com.structify.model.User;
import com.structify.repository.AIEstimationRepository;
import com.structify.repository.BuilderRepository;
import com.structify.repository.UserRepository;
import com.structify.service.GeminiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/user/estimator")
public class AIEstimationController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AIEstimationRepository aiEstimationRepository;

    @Autowired
    private BuilderRepository builderRepository;

    @Autowired
    private GeminiService geminiService;

    @GetMapping
    public String showForm(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        // Check if there is an existing estimation to display as initial values
        Optional<AIEstimation> existing = aiEstimationRepository.findByUserId(user.getId());
        if (existing.isPresent()) {
            model.addAttribute("estimation", existing.get());
        } else {
            model.addAttribute("estimation", new AIEstimation());
        }

        return "user/estimator-form";
    }

    @PostMapping
    public String processEstimation(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("location") String location,
            @RequestParam("plotSize") BigDecimal plotSize,
            @RequestParam("floors") Integer floors,
            @RequestParam("constructionType") String constructionType,
            @RequestParam("materialQuality") String materialQuality,
            @RequestParam(value = "landStatus", defaultValue = "Already Own Land") String landStatus,
            Model model) {

        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        // Form Validation
        if (location == null || location.trim().isEmpty() ||
                plotSize == null || plotSize.compareTo(BigDecimal.ZERO) <= 0 ||
                floors == null || floors < 1 ||
                constructionType == null || constructionType.trim().isEmpty() ||
                materialQuality == null || materialQuality.trim().isEmpty()) {
            model.addAttribute("errorMsg", "Please provide valid inputs. Plot size must be positive and floors must be 1 or more.");
            model.addAttribute("estimation", new AIEstimation());
            return "user/estimator-form";
        }

        // Generate estimation with land status parameter
        AIEstimation result = geminiService.generateEstimation(user, location.trim(), plotSize, floors, constructionType.trim(), materialQuality.trim(), landStatus.trim());

        // Upsert database logic to satisfy unique user_id constraint
        Optional<AIEstimation> existingOpt = aiEstimationRepository.findByUserId(user.getId());
        if (existingOpt.isPresent()) {
            AIEstimation existing = existingOpt.get();
            existing.setLocation(result.getLocation());
            existing.setPlotSize(result.getPlotSize());
            existing.setFloors(result.getFloors());
            existing.setConstructionType(result.getConstructionType());
            existing.setMaterialQuality(result.getMaterialQuality());
            existing.setEstimatedCost(result.getEstimatedCost());
            existing.setMaterialBreakdown(result.getMaterialBreakdown());
            existing.setLabourBreakdown(result.getLabourBreakdown());
            existing.setTimelineWeeks(result.getTimelineWeeks());
            aiEstimationRepository.save(existing);
        } else {
            aiEstimationRepository.save(result);
        }

        return "redirect:/user/estimator/result";
    }

    @GetMapping("/result")
    public String showResult(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        Optional<AIEstimation> estimationOpt = aiEstimationRepository.findByUserId(user.getId());
        if (estimationOpt.isEmpty()) {
            return "redirect:/user/estimator";
        }

        AIEstimation estimation = estimationOpt.get();
        model.addAttribute("estimation", estimation);

        // Fetch recommended builders in the matching location
        List<Builder> recommended = builderRepository.searchVettedBuilders(
                null,                  // No specific keyword
                estimation.getLocation(), // Location matching the estimate
                null,                  // No specific specialization
                null,                  // Budget min
                null,                  // Budget max
                null,                  // Experience
                null                   // Rating
        );

        // Fallback: if no builders match that specific city location, show any approved builder
        if (recommended.isEmpty()) {
            recommended = builderRepository.searchVettedBuilders(null, null, null, null, null, null, null);
        }

        // Limit recommendations to top 3 builders to keep layout clean
        if (recommended.size() > 3) {
            recommended = recommended.subList(0, 3);
        }

        model.addAttribute("recommendedBuilders", recommended);

        return "user/estimator-result";
    }
}
