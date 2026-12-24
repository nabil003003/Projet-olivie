package ma.emsi.olv2.review.controller;

import jakarta.validation.Valid;
import ma.emsi.olv2.review.dto.ReviewDecisionRequest;
import ma.emsi.olv2.review.entity.AgronomistReview;
import ma.emsi.olv2.review.service.AgronomistReviewService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/agronomist-reviews")
public class AgronomistReviewController {

    private final AgronomistReviewService service;

    public AgronomistReviewController(AgronomistReviewService service) {
        this.service = service;
    }

    @GetMapping
    public List<AgronomistReview> list(@RequestParam(required = false) String statut) {
        return service.listReviews(statut);
    }

    @PostMapping("/{diagnosisId}/decision")
    @PreAuthorize("hasAnyRole('AGRONOME','ADMIN')")
    public AgronomistReview decide(
            @PathVariable UUID diagnosisId,
            @Valid @RequestBody ReviewDecisionRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String agronomist = jwt != null ? jwt.getClaimAsString("preferred_username") : "agronome";
        return service.submitDecision(diagnosisId, request, agronomist);
    }
}
