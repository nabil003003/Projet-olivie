package ma.emsi.olv2.alert.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "plant_health_alerts")
public class PlantHealthAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID diagnosisId;

    @Column(nullable = false)
    private UUID reviewId;

    @Column(nullable = false)
    private UUID imageId;

    @Column(nullable = false)
    private String parcelleId;

    @Column(nullable = false)
    private String variete;

    @Column(nullable = false)
    private double surfaceM2;

    @Column(nullable = false)
    private String diseaseClass;

    @Column(nullable = false)
    private double confidence;

    @Column(nullable = false)
    private int gravite;

    @Column(nullable = false)
    private double priorityScore; // gravite * surfaceM2 * confidence

    @Column(nullable = false)
    private String priorityLevel; // FAIBLE (<100), MOYENNE (100-500), CRITIQUE (>=500)

    @Column(nullable = false, length = 600)
    private String recommendation;

    private String agronomistComment;

    @Column(nullable = false)
    private String validatedBy;

    @Column(nullable = false)
    private String alertStatus; // OUVERTE, PRISE_EN_CHARGE

    @Column(nullable = false)
    private String notificationStatus; // NOTIFIEE

    @Column(nullable = false)
    private Instant createdAt;

    private Instant acknowledgedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public void setDiagnosisId(UUID diagnosisId) { this.diagnosisId = diagnosisId; }
    public UUID getReviewId() { return reviewId; }
    public void setReviewId(UUID reviewId) { this.reviewId = reviewId; }
    public UUID getImageId() { return imageId; }
    public void setImageId(UUID imageId) { this.imageId = imageId; }
    public String getParcelleId() { return parcelleId; }
    public void setParcelleId(String parcelleId) { this.parcelleId = parcelleId; }
    public String getVariete() { return variete; }
    public void setVariete(String variete) { this.variete = variete; }
    public double getSurfaceM2() { return surfaceM2; }
    public void setSurfaceM2(double surfaceM2) { this.surfaceM2 = surfaceM2; }
    public String getDiseaseClass() { return diseaseClass; }
    public void setDiseaseClass(String diseaseClass) { this.diseaseClass = diseaseClass; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public int getGravite() { return gravite; }
    public void setGravite(int gravite) { this.gravite = gravite; }
    public double getPriorityScore() { return priorityScore; }
    public void setPriorityScore(double priorityScore) { this.priorityScore = priorityScore; }
    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }
    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    public String getAgronomistComment() { return agronomistComment; }
    public void setAgronomistComment(String agronomistComment) { this.agronomistComment = agronomistComment; }
    public String getValidatedBy() { return validatedBy; }
    public void setValidatedBy(String validatedBy) { this.validatedBy = validatedBy; }
    public String getAlertStatus() { return alertStatus; }
    public void setAlertStatus(String alertStatus) { this.alertStatus = alertStatus; }
    public String getNotificationStatus() { return notificationStatus; }
    public void setNotificationStatus(String notificationStatus) { this.notificationStatus = notificationStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
}
