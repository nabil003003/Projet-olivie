package ma.emsi.olv2.diagnosis.messaging;

import java.time.Instant;
import java.util.UUID;

public record DiagnosticDisponibleEvent(
        UUID eventId,
        UUID diagnosisId,
        UUID imageId,
        String parcelleId,
        String variete,
        double surfaceM2,
        String predictedClass,
        double confidence,
        String status,
        String modelVersion,
        Instant occurredAt
) {}
