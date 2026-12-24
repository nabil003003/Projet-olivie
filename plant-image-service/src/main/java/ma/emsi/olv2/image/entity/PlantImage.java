package ma.emsi.olv2.image.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "plant_images")
public class PlantImage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String parcelleId;

    @Column(nullable = false)
    private String variete;

    @Column(nullable = false)
    private String organe; // FEUILLE, FRUIT, ARBRE

    @Column(nullable = false)
    private double surfaceM2;

    @Column(nullable = false)
    private String originalFilename;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private long fileSizeBytes;

    @Column(nullable = false)
    private String minioObjectKey;

    private int width;
    private int height;
    private double blurScore;
    private double brightnessScore;
    private double qualityScore;

    @Column(nullable = false)
    private boolean imageInexploitable;

    private String rejectionReason;

    @Column(nullable = false)
    private String uploadedBy;

    @Column(nullable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getParcelleId() { return parcelleId; }
    public void setParcelleId(String parcelleId) { this.parcelleId = parcelleId; }
    public String getVariete() { return variete; }
    public void setVariete(String variete) { this.variete = variete; }
    public String getOrgane() { return organe; }
    public void setOrgane(String organe) { this.organe = organe; }
    public double getSurfaceM2() { return surfaceM2; }
    public void setSurfaceM2(double surfaceM2) { this.surfaceM2 = surfaceM2; }
    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public String getMinioObjectKey() { return minioObjectKey; }
    public void setMinioObjectKey(String minioObjectKey) { this.minioObjectKey = minioObjectKey; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }
    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
    public double getBlurScore() { return blurScore; }
    public void setBlurScore(double blurScore) { this.blurScore = blurScore; }
    public double getBrightnessScore() { return brightnessScore; }
    public void setBrightnessScore(double brightnessScore) { this.brightnessScore = brightnessScore; }
    public double getQualityScore() { return qualityScore; }
    public void setQualityScore(double qualityScore) { this.qualityScore = qualityScore; }
    public boolean isImageInexploitable() { return imageInexploitable; }
    public void setImageInexploitable(boolean imageInexploitable) { this.imageInexploitable = imageInexploitable; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public String getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(String uploadedBy) { this.uploadedBy = uploadedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
