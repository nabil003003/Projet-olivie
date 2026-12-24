package ma.emsi.olv2.diagnosis.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.emsi.olv2.diagnosis.dto.DiagnosisResponse;
import ma.emsi.olv2.diagnosis.dto.InferenceResponseDto;
import ma.emsi.olv2.diagnosis.dto.PlantImageMetadataDto;
import ma.emsi.olv2.diagnosis.entity.DiseaseDiagnosis;
import ma.emsi.olv2.diagnosis.messaging.DiagnosticDisponibleEvent;
import ma.emsi.olv2.diagnosis.repository.DiseaseDiagnosisRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class DiseaseDiagnosisService {

    private final DiseaseDiagnosisRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final RestClient plantImageClient;
    private final RestClient inferenceClient;
    private final String exchange;
    private final String routingKey;

    public DiseaseDiagnosisService(
            DiseaseDiagnosisRepository repository,
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            @Value("${clients.plant-image-url}") String plantImageUrl,
            @Value("${clients.inference-worker-url}") String inferenceWorkerUrl,
            @Value("${olv2.messaging.exchange}") String exchange,
            @Value("${olv2.messaging.routing-key-diagnostic-disponible}") String routingKey
    ) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.plantImageClient = RestClient.builder().baseUrl(plantImageUrl).build();
        this.inferenceClient = RestClient.builder().baseUrl(inferenceWorkerUrl).build();
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    @Transactional
    public DiagnosisResponse diagnose(UUID imageId, String bearerToken, String requestedBy) {
        // 1. Récupérer les métadonnées de l'image depuis plant-image-service
        PlantImageMetadataDto meta = plantImageClient.get()
                .uri("/api/plant-images/{id}", imageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                .retrieve()
                .body(PlantImageMetadataDto.class);

        if (meta == null) {
            throw new NoSuchElementException("Image introuvable : " + imageId);
        }

        // 2. Bloquer avant inférence si l'image est marquée inexploitable
        if (meta.imageInexploitable()) {
            throw new UnprocessableImageException(
                    "Image jugée inexploitable avant inférence IA : " + meta.rejectionReason()
            );
        }

        // 3. Télécharger le binaire de l'image
        byte[] imageBytes = plantImageClient.get()
                .uri("/api/plant-images/{id}/content", imageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                .retrieve()
                .body(byte[].class);

        if (imageBytes == null || imageBytes.length == 0) {
            throw new IllegalStateException("Impossible de récupérer le contenu binaire de l'image.");
        }

        // 4. Appeler le worker Python FastAPI (ViT-Tiny + Calibration T=0.828)
        ByteArrayResource resource = new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return meta.originalFilename() != null ? meta.originalFilename() : "leaf.jpg";
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", resource);

        InferenceResponseDto inference = inferenceClient.post()
                .uri("/predict")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(InferenceResponseDto.class);

        if (inference == null) {
            throw new IllegalStateException("Réponse vide du worker IA disease-inference-worker.");
        }

        // 5. Persister le diagnostic avec traçabilité complète (model_version, calibration, statut)
        DiseaseDiagnosis entity = new DiseaseDiagnosis();
        entity.setImageId(meta.imageId());
        entity.setParcelleId(meta.parcelleId());
        entity.setVariete(meta.variete());
        entity.setSurfaceM2(meta.surfaceM2());
        entity.setPredictedClass(inference.predictedClass());
        entity.setConfidence(inference.confidence());
        entity.setProbabilitiesJson(toJson(inference.probabilities()));
        entity.setStatus(inference.status());
        entity.setTemperature(inference.temperature());
        entity.setAbstentionThreshold(inference.abstentionThreshold());
        entity.setModelVersion(inference.modelVersion());
        entity.setWeightsStatus(inference.weightsStatus());
        entity.setInferenceTimeMs(inference.inferenceTimeMs());
        entity.setRequestedBy(requestedBy);

        DiseaseDiagnosis saved = repository.save(entity);

        // 6. Publier l'événement RabbitMQ DiagnosticDisponible vers agronomist-review-service
        DiagnosticDisponibleEvent event = new DiagnosticDisponibleEvent(
                UUID.randomUUID(),
                saved.getId(),
                saved.getImageId(),
                saved.getParcelleId(),
                saved.getVariete(),
                saved.getSurfaceM2(),
                saved.getPredictedClass(),
                saved.getConfidence(),
                saved.getStatus(),
                saved.getModelVersion(),
                Instant.now()
        );
        rabbitTemplate.convertAndSend(exchange, routingKey, event);

        return toResponse(saved);
    }

    public List<DiagnosisResponse> listAll() {
        return repository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    public DiagnosisResponse getById(UUID id) {
        DiseaseDiagnosis entity = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic introuvable : " + id));
        return toResponse(entity);
    }

    private DiagnosisResponse toResponse(DiseaseDiagnosis e) {
        return new DiagnosisResponse(
                e.getId(),
                e.getImageId(),
                e.getParcelleId(),
                e.getVariete(),
                e.getSurfaceM2(),
                e.getPredictedClass(),
                e.getConfidence(),
                fromJson(e.getProbabilitiesJson()),
                e.getStatus(),
                e.getTemperature(),
                e.getAbstentionThreshold(),
                e.getModelVersion(),
                e.getWeightsStatus(),
                e.getInferenceTimeMs(),
                e.getRequestedBy(),
                e.getCreatedAt()
        );
    }

    private String toJson(Map<String, Double> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Double> fromJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    public static class UnprocessableImageException extends RuntimeException {
        public UnprocessableImageException(String message) {
            super(message);
        }
    }
}
