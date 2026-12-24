package ma.emsi.olv2.review.repository;

import ma.emsi.olv2.review.entity.AgronomistReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgronomistReviewRepository extends JpaRepository<AgronomistReview, UUID> {
    Optional<AgronomistReview> findByDiagnosisId(UUID diagnosisId);
    List<AgronomistReview> findAllByOrderByCreatedAtDesc();
    List<AgronomistReview> findByReviewStatusOrderByCreatedAtDesc(String reviewStatus);
}
