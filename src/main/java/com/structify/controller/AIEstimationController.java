package com.structify.controller;

import com.structify.model.AIEstimation;
import com.structify.model.Builder;
import com.structify.model.User;
import com.structify.repository.AIEstimationRepository;
import com.structify.service.BuilderService;
import com.structify.service.GeminiService;
import com.structify.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/user/estimator")
public class AIEstimationController {

    @Autowired
    private GeminiService geminiService;

    @Autowired
    private UserService userService;

    @Autowired
    private BuilderService builderService;

    @Autowired
    private AIEstimationRepository aiEstimationRepository;

    @GetMapping
    public String showEstimatorForm(
            @RequestParam(value = "fromId", required = false) UUID fromId,
            @RequestParam(value = "fresh", required = false) Boolean fresh,
            Principal principal,
            Model model) {
        AIEstimation est = null;
        int historyCount = 0;
        if (principal != null) {
            User user = userService.findByEmail(principal.getName());
            if (user != null) {
                historyCount = aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size();
                if (!Boolean.TRUE.equals(fresh)) {
                    if (fromId != null) {
                        est = aiEstimationRepository.findByIdAndUserId(fromId, user.getId()).orElse(null);
                    }
                    if (est == null) {
                        est = aiEstimationRepository.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
                    }
                }
            }
        }
        if (est == null) {
            est = new AIEstimation();
        }
        model.addAttribute("estimation", est);
        model.addAttribute("historyCount", historyCount);
        return "user/estimator-form";
    }

    @GetMapping("/history")
    public String showHistory(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userService.findByEmail(principal.getName());
        List<AIEstimation> history = user != null
                ? aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                : Collections.emptyList();
        model.addAttribute("history", history);
        return "user/estimator-history";
    }

    @GetMapping("/{id}")
    public String viewSavedEstimate(@PathVariable("id") UUID id, Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userService.findByEmail(principal.getName());
        if (user == null) {
            return "redirect:/login";
        }
        AIEstimation est = aiEstimationRepository.findByIdAndUserId(id, user.getId()).orElse(null);
        if (est == null) {
            return "redirect:/user/estimator/history";
        }
        model.addAttribute("estimation", est);
        model.addAttribute("taskBreakdown", geminiService.resolveTaskBreakdown(est));
        model.addAttribute("recommendedBuilders", findRecommendedBuilders(est));
        return "user/estimator-result";
    }

    @PostMapping("/{id}/delete")
    public String deleteEstimate(@PathVariable("id") UUID id, Principal principal, RedirectAttributes redirectAttributes) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userService.findByEmail(principal.getName());
        if (user != null) {
            aiEstimationRepository.findByIdAndUserId(id, user.getId()).ifPresent(est -> {
                aiEstimationRepository.delete(est);
                redirectAttributes.addFlashAttribute("successMsg", "Estimation removed from history.");
            });
        }
        return "redirect:/user/estimator/history";
    }

    @PostMapping({"", "/calculate"})
    public String calculateEstimate(
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "plotSize", required = false) BigDecimal plotSize,
            @RequestParam(value = "floors", required = false) Integer floors,
            @RequestParam(value = "constructionType", defaultValue = "Residential") String constructionType,
            @RequestParam(value = "materialQuality", defaultValue = "Standard") String materialQuality,
            @RequestParam(value = "landStatus", defaultValue = "Already Own Land") String landStatus,
            Principal principal,
            Model model) {

        User currentUser = null;
        int historyCount = 0;
        if (principal != null) {
            currentUser = userService.findByEmail(principal.getName());
            if (currentUser != null) {
                historyCount = aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId()).size();
            }
        }

        // Input validation with friendly feedback on the form
        if (location == null || location.trim().isEmpty()
                || plotSize == null || plotSize.compareTo(BigDecimal.ZERO) <= 0
                || floors == null || floors < 1 || floors > 100) {
            AIEstimation draft = new AIEstimation();
            draft.setLocation(location);
            draft.setPlotSize(plotSize);
            draft.setFloors(floors);
            draft.setConstructionType(constructionType);
            draft.setMaterialQuality(materialQuality);
            draft.setLandStatus(landStatus);
            model.addAttribute("estimation", draft);
            model.addAttribute("historyCount", historyCount);
            model.addAttribute("errorMsg", "Please enter a valid city, a positive plot size (sq ft), and floors between 1 and 100.");
            return "user/estimator-form";
        }

        AIEstimation estimation = geminiService.generateEstimation(
                currentUser, location.trim(), plotSize, floors, constructionType, materialQuality, landStatus);

        if (currentUser != null && estimation != null) {
            estimation.setUser(currentUser);
            estimation = aiEstimationRepository.save(estimation);
        }

        model.addAttribute("estimation", estimation);
        model.addAttribute("taskBreakdown", geminiService.resolveTaskBreakdown(estimation));
        model.addAttribute("recommendedBuilders", findRecommendedBuilders(estimation));

        return "user/estimator-result";
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public String handleInvalidInput(Principal principal, Model model) {
        int historyCount = 0;
        if (principal != null) {
            User user = userService.findByEmail(principal.getName());
            if (user != null) {
                historyCount = aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size();
            }
        }
        model.addAttribute("estimation", new AIEstimation());
        model.addAttribute("historyCount", historyCount);
        model.addAttribute("errorMsg", "Please enter valid numeric values for plot size (sq ft) and number of floors.");
        return "user/estimator-form";
    }

    private List<Builder> findRecommendedBuilders(AIEstimation estimation) {
        List<Builder> approved = builderService.getAllApprovedBuilders();
        if (estimation == null || approved.isEmpty()) {
            return approved;
        }
        BigDecimal estCost = estimation.getEstimatedCost();
        String locLower = estimation.getLocation() != null ? estimation.getLocation().trim().toLowerCase() : "";
        String typeLower = estimation.getConstructionType() != null ? estimation.getConstructionType().trim().toLowerCase() : "";

        return approved.stream()
                .sorted(Comparator
                        .comparingInt((Builder b) -> scoreBuilderMatch(b, locLower, typeLower, estCost)).reversed()
                        .thenComparing(b -> b.getRating() != null ? b.getRating() : BigDecimal.ZERO, Comparator.reverseOrder()))
                .limit(6)
                .toList();
    }

    private int scoreBuilderMatch(Builder b, String locLower, String typeLower, BigDecimal estCost) {
        int score = 0;
        if (!locLower.isEmpty() && b.getLocation() != null) {
            String bLoc = b.getLocation().toLowerCase();
            String firstToken = locLower.split("[,\\s]+")[0];
            if (bLoc.contains(locLower) || (!firstToken.isEmpty() && bLoc.contains(firstToken))) {
                score += 4;
            }
        }
        if (!typeLower.isEmpty() && b.getSpecialization() != null) {
            String spec = b.getSpecialization().toLowerCase();
            if ((typeLower.contains("commercial") && spec.contains("commercial"))
                    || (typeLower.contains("steel") && (spec.contains("steel") || spec.contains("industrial") || spec.contains("modular")))
                    || (typeLower.contains("residential") && (spec.contains("residential") || spec.contains("villa") || spec.contains("apartment") || spec.contains("bungalow") || spec.contains("home")))
                    || (typeLower.contains("concrete") && (spec.contains("civil") || spec.contains("residential") || spec.contains("commercial")))) {
                score += 2;
            }
        }
        if (estCost != null && b.getBudgetRangeMin() != null && b.getBudgetRangeMax() != null
                && b.getBudgetRangeMin().compareTo(estCost) <= 0
                && b.getBudgetRangeMax().compareTo(estCost) >= 0) {
            score += 3;
        }
        return score;
    }
}
