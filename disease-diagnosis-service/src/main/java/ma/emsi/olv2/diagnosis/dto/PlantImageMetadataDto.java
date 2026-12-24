package ma.emsi.olv2.diagnosis.dto;

import java.util.UUID;

public record PlantImageMetadataDto(
        UUID imageId,
        String parcelleId,
        String variete,
        String organe,
        double surfaceM2,
        String originalFilename,
        String contentType,
        double qualityScore,
        boolean imageInexploitable,
        String rejectionReason
) {}
