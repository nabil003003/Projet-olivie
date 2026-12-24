package ma.emsi.olv2.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ReviewDecisionRequest(
        @NotBlank String decision, // CONFIRME, CORRIGE, REJETE
        String finalClass,         // Obligatoire si CORRIGE (Healthy, aculus_olearius, olive_peacock_spot)
        @Min(1) @Max(5) Integer gravite,
        String commentaire
) {}
