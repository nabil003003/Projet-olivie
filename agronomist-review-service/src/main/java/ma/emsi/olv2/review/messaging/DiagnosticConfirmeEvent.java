package ma.emsi.olv2.review.messaging;

import java.time.Instant;
import java.util.UUID;

public record DiagnosticConfirmeEvent(
        UUID eventId,
        UUID reviewId,
        UUID diagnosisId,
        UUID imageId,
        String parcelleId,
        String variete,
        double surfaceM2,
        String diseaseClass,
        double confidence,
        int gravite,
        String agronomistComment,
        String reviewedBy,
        Instant confirmedAt
) {}
