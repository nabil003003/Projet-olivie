package ma.emsi.olv2.alert.service;

import ma.emsi.olv2.alert.entity.PlantHealthAlert;
import ma.emsi.olv2.alert.entity.ProcessedEvent;
import ma.emsi.olv2.alert.messaging.DiagnosticConfirmeEvent;
import ma.emsi.olv2.alert.repository.PlantHealthAlertRepository;
import ma.emsi.olv2.alert.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class PlantHealthAlertService {

    private static final Logger log = LoggerFactory.getLogger(PlantHealthAlertService.class);

    private final PlantHealthAlertRepository alertRepository;
    private final ProcessedEventRepository processedEventRepository;

    public PlantHealthAlertService(
            PlantHealthAlertRepository alertRepository,
            ProcessedEventRepository processedEventRepository
    ) {
        this.alertRepository = alertRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @RabbitListener(queues = "${olv2.messaging.queue-diagnostic-confirme}")
    @Transactional
    public void onDiagnosticConfirme(DiagnosticConfirmeEvent event) {
        if (event.eventId() != null && processedEventRepository.existsById(event.eventId())) {
            return;
        }
        if (alertRepository.findByDiagnosisId(event.diagnosisId()).isPresent()) {
            return;
        }

        // Formule de priorité OLV-2 (Sprint 2) : gravité × surfaceM2 × confiance
        double score = Math.round(event.gravite() * event.surfaceM2() * event.confidence() * 100.0) / 100.0;
        String level;
        if (score >= 500.0) {
            level = "CRITIQUE";
        } else if (score >= 100.0) {
            level = "MOYENNE";
        } else {
            level = "FAIBLE";
        }

        PlantHealthAlert alert = new PlantHealthAlert();
        alert.setDiagnosisId(event.diagnosisId());
        alert.setReviewId(event.reviewId());
        alert.setImageId(event.imageId());
        alert.setParcelleId(event.parcelleId());
        alert.setVariete(event.variete());
        alert.setSurfaceM2(event.surfaceM2());
        alert.setDiseaseClass(event.diseaseClass());
        alert.setConfidence(event.confidence());
        alert.setGravite(event.gravite());
        alert.setPriorityScore(score);
        alert.setPriorityLevel(level);
        alert.setRecommendation(buildRecommendation(event.diseaseClass()));
        alert.setAgronomistComment(event.agronomistComment());
        alert.setValidatedBy(event.reviewedBy());
        alert.setAlertStatus("OUVERTE");
        alert.setNotificationStatus("NOTIFIEE");

        PlantHealthAlert saved = alertRepository.save(alert);
        if (event.eventId() != null) {
            processedEventRepository.save(new ProcessedEvent(event.eventId()));
        }

        log.info("[NOTIFICATION OLV-2] Alerte {} ({}, score={}) créée pour parcelle {} — Maladie={} (validée par {})",
                saved.getId(), level, score, saved.getParcelleId(), saved.getDiseaseClass(), saved.getValidatedBy());
    }

    public List<PlantHealthAlert> listAlerts(String parcelleId) {
        if (parcelleId != null && !parcelleId.isBlank()) {
            return alertRepository.findByParcelleIdOrderByPriorityScoreDescCreatedAtDesc(parcelleId);
        }
        return alertRepository.findAllByOrderByPriorityScoreDescCreatedAtDesc();
    }

    @Transactional
    public PlantHealthAlert acknowledge(UUID alertId) {
        PlantHealthAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new NoSuchElementException("Alerte introuvable : " + alertId));
        alert.setAlertStatus("PRISE_EN_CHARGE");
        alert.setAcknowledgedAt(Instant.now());
        return alertRepository.save(alert);
    }

    private String buildRecommendation(String diseaseClass) {
        return switch (diseaseClass) {
            case "olive_peacock_spot" ->
                    "Œil de paon (Spilocaea oleagina) confirmé : planifier une taille d'aération et un traitement cuprique préventif/curatif selon conditions météo.";
            case "aculus_olearius" ->
                    "Acariose de l'olivier (Aculus olearius) confirmée : inspecter les jeunes pousses et envisager une intervention acaricide ciblée validée sur le terrain.";
            default ->
                    "Symptôme phytosanitaire confirmé : suivre l'évolution sur la parcelle et appliquer le protocole de l'agronome.";
        };
    }
}
