package ma.emsi.olv2.review.service;

import ma.emsi.olv2.review.dto.ReviewDecisionRequest;
import ma.emsi.olv2.review.entity.AgronomistReview;
import ma.emsi.olv2.review.entity.ProcessedEvent;
import ma.emsi.olv2.review.messaging.DiagnosticConfirmeEvent;
import ma.emsi.olv2.review.messaging.DiagnosticDisponibleEvent;
import ma.emsi.olv2.review.repository.AgronomistReviewRepository;
import ma.emsi.olv2.review.repository.ProcessedEventRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

@Service
public class AgronomistReviewService {

    private static final Set<String> ALLOWED_DECISIONS = Set.of("CONFIRME", "CORRIGE", "REJETE");
    private static final Set<String> ALLOWED_CLASSES = Set.of("Healthy", "aculus_olearius", "olive_peacock_spot");

    private final AgronomistReviewRepository reviewRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String confirmedRoutingKey;

    public AgronomistReviewService(
            AgronomistReviewRepository reviewRepository,
            ProcessedEventRepository processedEventRepository,
            RabbitTemplate rabbitTemplate,
            @Value("${olv2.messaging.exchange}") String exchange,
            @Value("${olv2.messaging.routing-key-diagnostic-confirme}") String confirmedRoutingKey
    ) {
        this.reviewRepository = reviewRepository;
        this.processedEventRepository = processedEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.confirmedRoutingKey = confirmedRoutingKey;
    }

    @RabbitListener(queues = "${olv2.messaging.queue-diagnostic-disponible}")
    @Transactional
    public void onDiagnosticDisponible(DiagnosticDisponibleEvent event) {
        if (event.eventId() != null && processedEventRepository.existsById(event.eventId())) {
            return; // Idempotence : événement déjà traité
        }
        if (reviewRepository.findByDiagnosisId(event.diagnosisId()).isPresent()) {
            return;
        }

        AgronomistReview review = new AgronomistReview();
        review.setDiagnosisId(event.diagnosisId());
        review.setImageId(event.imageId());
        review.setParcelleId(event.parcelleId());
        review.setVariete(event.variete());
        review.setSurfaceM2(event.surfaceM2());
        review.setAiPredictedClass(event.predictedClass());
        review.setAiConfidence(event.confidence());
        review.setAiStatus(event.status());
        review.setModelVersion(event.modelVersion());
        review.setReviewStatus("EN_ATTENTE");

        reviewRepository.save(review);
        if (event.eventId() != null) {
            processedEventRepository.save(new ProcessedEvent(event.eventId()));
        }
    }

    public List<AgronomistReview> listReviews(String statut) {
        if (statut != null && !statut.isBlank()) {
            return reviewRepository.findByReviewStatusOrderByCreatedAtDesc(statut.toUpperCase());
        }
        return reviewRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public AgronomistReview submitDecision(UUID diagnosisId, ReviewDecisionRequest request, String agronomist) {
        AgronomistReview review = reviewRepository.findByDiagnosisId(diagnosisId)
                .orElseThrow(() -> new NoSuchElementException("Aucun diagnostic en file pour : " + diagnosisId));

        if (!"EN_ATTENTE".equals(review.getReviewStatus())) {
            throw new IllegalStateException("Ce diagnostic a déjà été traité (" + review.getReviewStatus() + ").");
        }

        String decision = request.decision().toUpperCase();
        if (!ALLOWED_DECISIONS.contains(decision)) {
            throw new IllegalArgumentException("Décision invalide. Valeurs autorisées : CONFIRME, CORRIGE, REJETE.");
        }

        String finalClass;
        if ("CORRIGE".equals(decision)) {
            if (request.finalClass() == null || !ALLOWED_CLASSES.contains(request.finalClass())) {
                throw new IllegalArgumentException(
                        "Pour une correction, finalClass doit être dans : Healthy, aculus_olearius, olive_peacock_spot."
                );
            }
            finalClass = request.finalClass();
        } else if ("CONFIRME".equals(decision)) {
            finalClass = review.getAiPredictedClass();
        } else {
            finalClass = null;
        }

        int gravite = request.gravite() != null ? request.gravite() : 3;

        review.setReviewStatus(decision);
        review.setFinalClass(finalClass);
        review.setGravite(gravite);
        review.setCommentaire(request.commentaire());
        review.setReviewedBy(agronomist);
        review.setReviewedAt(Instant.now());

        AgronomistReview saved = reviewRepository.save(review);

        // Règle métier OLV-2 : une alerte n'est déclenchée qu'après confirmation/correction humaine d'une MALADIE
        if (!"REJETE".equals(decision) && finalClass != null && !"Healthy".equalsIgnoreCase(finalClass)) {
            DiagnosticConfirmeEvent confirmedEvent = new DiagnosticConfirmeEvent(
                    UUID.randomUUID(),
                    saved.getId(),
                    saved.getDiagnosisId(),
                    saved.getImageId(),
                    saved.getParcelleId(),
                    saved.getVariete(),
                    saved.getSurfaceM2(),
                    finalClass,
                    saved.getAiConfidence(),
                    gravite,
                    saved.getCommentaire(),
                    agronomist,
                    saved.getReviewedAt()
            );
            rabbitTemplate.convertAndSend(exchange, confirmedRoutingKey, confirmedEvent);
        }

        return saved;
    }
}
