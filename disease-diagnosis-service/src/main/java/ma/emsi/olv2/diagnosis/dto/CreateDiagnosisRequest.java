package ma.emsi.olv2.diagnosis.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateDiagnosisRequest(@NotNull UUID imageId) {}
