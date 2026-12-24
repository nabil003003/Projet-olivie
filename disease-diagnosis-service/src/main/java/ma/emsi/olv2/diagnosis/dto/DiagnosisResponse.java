package ma.emsi.olv2.diagnosis.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record DiagnosisResponse(
        UUID diagnosisId,
        UUID imageId,
        String parcelleId,
        String variete,
        double surfaceM2,
        String predictedClass,
        double confidence,
        Map<String, Double> probabilities,
        String status,
        double temperature,
        double abstentionThreshold,
        String modelVersion,
        String weightsStatus,
        long inferenceTimeMs,
        String requestedBy,
        Instant createdAt
) {}
