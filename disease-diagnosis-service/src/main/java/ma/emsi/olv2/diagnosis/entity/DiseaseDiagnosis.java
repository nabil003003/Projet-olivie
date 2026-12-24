package ma.emsi.olv2.diagnosis.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "disease_diagnoses")
public class DiseaseDiagnosis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID imageId;

    @Column(nullable = false)
    private String parcelleId;

    @Column(nullable = false)
    private String variete;

    @Column(nullable = false)
    private double surfaceM2;

    @Column(nullable = false)
    private String predictedClass; // Healthy, aculus_olearius, olive_peacock_spot

    @Column(nullable = false)
    private double confidence; // Probabilité calibrée (0..1)

    @Column(nullable = false, length = 1000)
    private String probabilitiesJson;

    @Column(nullable = false)
    private String status; // AUTOMATIQUE ou ABSTENTION

    private double temperature;
    private double abstentionThreshold;

    @Column(nullable = false)
    private String modelVersion;

    private String weightsStatus;
    private long inferenceTimeMs;

    @Column(nullable = false)
    private String requestedBy;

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
    public UUID getImageId() { return imageId; }
    public void setImageId(UUID imageId) { this.imageId = imageId; }
    public String getParcelleId() { return parcelleId; }
    public void setParcelleId(String parcelleId) { this.parcelleId = parcelleId; }
    public String getVariete() { return variete; }
    public void setVariete(String variete) { this.variete = variete; }
    public double getSurfaceM2() { return surfaceM2; }
    public void setSurfaceM2(double surfaceM2) { this.surfaceM2 = surfaceM2; }
    public String getPredictedClass() { return predictedClass; }
    public void setPredictedClass(String predictedClass) { this.predictedClass = predictedClass; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getProbabilitiesJson() { return probabilitiesJson; }
    public void setProbabilitiesJson(String probabilitiesJson) { this.probabilitiesJson = probabilitiesJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }
    public double getAbstentionThreshold() { return abstentionThreshold; }
    public void setAbstentionThreshold(double abstentionThreshold) { this.abstentionThreshold = abstentionThreshold; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getWeightsStatus() { return weightsStatus; }
    public void setWeightsStatus(String weightsStatus) { this.weightsStatus = weightsStatus; }
    public long getInferenceTimeMs() { return inferenceTimeMs; }
    public void setInferenceTimeMs(long inferenceTimeMs) { this.inferenceTimeMs = inferenceTimeMs; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
