package com.structify.service;

import com.structify.model.Builder;
import com.structify.model.Review;
import com.structify.model.User;
import com.structify.repository.BuilderRepository;
import com.structify.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private BuilderRepository builderRepository;

    @Autowired
    private NotificationService notificationService;


    /**
     * Retrieves all reviews submitted for a specific builder.
     */
    public List<Review> getBuilderReviews(UUID builderId) {
        return reviewRepository.findByBuilderIdOrderByCreatedAtDesc(builderId);
    }

    /**
     * Submits a review and updates the builder's average rating.
     */
    @Transactional
    public Review submitReview(User user, Builder builder, Integer rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }

        Review review = new Review(user, builder, rating, comment);
        Review saved = reviewRepository.save(review);

        // Calculate and update builder's average rating
        Double avgRating = reviewRepository.getAverageRatingForBuilder(builder.getId());
        if (avgRating != null) {
            builder.setRating(BigDecimal.valueOf(avgRating).setScale(2, RoundingMode.HALF_UP));
            builderRepository.save(builder);
        }

        // Notify builder user
        notificationService.sendNotification(
            builder.getUser(),
            "A new " + rating + "-star review has been posted on your company profile by client " + user.getEmail() + ".",
            "ALERT"
        );

        return saved;
    }
}
