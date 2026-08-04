package com.structify.controller;

import com.structify.model.Builder;
import com.structify.model.User;
import com.structify.repository.BuilderRepository;
import com.structify.repository.UserRepository;
import com.structify.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;
import java.util.UUID;

@Controller
public class ReviewController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BuilderRepository builderRepository;

    @Autowired
    private ReviewService reviewService;

    @PostMapping("/user/builders/{id}/reviews")
    public String addReview(
            @PathVariable("id") UUID builderId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("rating") Integer rating,
            @RequestParam("comment") String comment,
            Model model) {

        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        Optional<Builder> builderOpt = builderRepository.findById(builderId);
        if (builderOpt.isEmpty()) {
            return "redirect:/user/builders";
        }

        if (rating == null || rating < 1 || rating > 5) {
            return "redirect:/user/builders/" + builderId + "?error=invalid_rating";
        }

        reviewService.submitReview(user, builderOpt.get(), rating, comment != null ? comment.trim() : "");

        return "redirect:/user/builders/" + builderId + "?success=review_added";
    }
}
