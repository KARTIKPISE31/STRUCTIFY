package com.structify.repository;

import com.structify.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReviewRepository extends JpaRepository<Review, UUID> {
    List<Review> findByBuilderIdOrderByCreatedAtDesc(UUID builderId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.builder.id = :builderId")
    Double getAverageRatingForBuilder(@Param("builderId") UUID builderId);
}
