package ma.emsi.olv2.image.dto;

import ma.emsi.olv2.image.entity.PlantImage;

import java.time.Instant;
import java.util.UUID;

public record PlantImageResponse(
        UUID imageId,
        String parcelleId,
        String variete,
        String organe,
        double surfaceM2,
        String originalFilename,
        String contentType,
        long fileSizeBytes,
        String minioUri,
        int width,
        int height,
        double blurScore,
        double brightnessScore,
        double qualityScore,
        boolean imageInexploitable,
        String rejectionReason,
        String uploadedBy,
        Instant createdAt
) {
    public static PlantImageResponse from(PlantImage img, String bucket) {
        return new PlantImageResponse(
                img.getId(),
                img.getParcelleId(),
                img.getVariete(),
                img.getOrgane(),
                img.getSurfaceM2(),
                img.getOriginalFilename(),
                img.getContentType(),
                img.getFileSizeBytes(),
                "minio://" + bucket + "/" + img.getMinioObjectKey(),
                img.getWidth(),
                img.getHeight(),
                img.getBlurScore(),
                img.getBrightnessScore(),
                img.getQualityScore(),
                img.isImageInexploitable(),
                img.getRejectionReason(),
                img.getUploadedBy(),
                img.getCreatedAt()
        );
    }
}
