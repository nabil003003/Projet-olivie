package ma.emsi.olv2.review.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agronomist_reviews")
public class AgronomistReview {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID diagnosisId;

    @Column(nullable = false)
    private UUID imageId;

    @Column(nullable = false)
    private String parcelleId;

    @Column(nullable = false)
    private String variete;

    @Column(nullable = false)
    private double surfaceM2;

    @Column(nullable = false)
    private String aiPredictedClass;

    @Column(nullable = false)
    private double aiConfidence;

    @Column(nullable = false)
    private String aiStatus; // AUTOMATIQUE / ABSTENTION

    @Column(nullable = false)
    private String modelVersion;

    @Column(nullable = false)
    private String reviewStatus; // EN_ATTENTE, CONFIRME, CORRIGE, REJETE

    private String finalClass;
    private Integer gravite; // 1..5
    private String commentaire;
    private String reviewedBy;
    private Instant reviewedAt;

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
    public UUID getDiagnosisId() { return diagnosisId; }
    public void setDiagnosisId(UUID diagnosisId) { this.diagnosisId = diagnosisId; }
    public UUID getImageId() { return imageId; }
    public void setImageId(UUID imageId) { this.imageId = imageId; }
    public String getParcelleId() { return parcelleId; }
    public void setParcelleId(String parcelleId) { this.parcelleId = parcelleId; }
    public String getVariete() { return variete; }
    public void setVariete(String variete) { this.variete = variete; }
    public double getSurfaceM2() { return surfaceM2; }
    public void setSurfaceM2(double surfaceM2) { this.surfaceM2 = surfaceM2; }
    public String getAiPredictedClass() { return aiPredictedClass; }
    public void setAiPredictedClass(String aiPredictedClass) { this.aiPredictedClass = aiPredictedClass; }
    public double getAiConfidence() { return aiConfidence; }
    public void setAiConfidence(double aiConfidence) { this.aiConfidence = aiConfidence; }
    public String getAiStatus() { return aiStatus; }
    public void setAiStatus(String aiStatus) { this.aiStatus = aiStatus; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getFinalClass() { return finalClass; }
    public void setFinalClass(String finalClass) { this.finalClass = finalClass; }
    public Integer getGravite() { return gravite; }
    public void setGravite(Integer gravite) { this.gravite = gravite; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
