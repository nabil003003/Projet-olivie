package ma.emsi.olv2.diagnosis.controller;

import jakarta.validation.Valid;
import ma.emsi.olv2.diagnosis.dto.CreateDiagnosisRequest;
import ma.emsi.olv2.diagnosis.dto.DiagnosisResponse;
import ma.emsi.olv2.diagnosis.service.DiseaseDiagnosisService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/disease-diagnoses")
public class DiseaseDiagnosisController {

    private final DiseaseDiagnosisService service;

    public DiseaseDiagnosisController(DiseaseDiagnosisService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DiagnosisResponse create(
            @Valid @RequestBody CreateDiagnosisRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String user = jwt != null ? jwt.getClaimAsString("preferred_username") : "system";
        String token = jwt != null ? jwt.getTokenValue() : "";
        return service.diagnose(request.imageId(), token, user);
    }

    @GetMapping
    public List<DiagnosisResponse> list() {
        return service.listAll();
    }

    @GetMapping("/{id}")
    public DiagnosisResponse getById(@PathVariable UUID id) {
        return service.getById(id);
    }
}
