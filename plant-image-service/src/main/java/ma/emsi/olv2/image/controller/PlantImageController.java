package ma.emsi.olv2.image.controller;

import ma.emsi.olv2.image.dto.PlantImageResponse;
import ma.emsi.olv2.image.service.PlantImageService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/plant-images")
public class PlantImageController {

    private final PlantImageService service;

    public PlantImageController(PlantImageService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PlantImageResponse upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam("parcelleId") String parcelleId,
            @RequestParam(value = "variete", defaultValue = "Picholine Marocaine") String variete,
            @RequestParam(value = "organe", defaultValue = "FEUILLE") String organe,
            @RequestParam(value = "surfaceM2", defaultValue = "250.0") double surfaceM2,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String user = jwt != null ? jwt.getClaimAsString("preferred_username") : "system";
        return service.uploadImage(file, parcelleId, variete, organe, surfaceM2, user);
    }

    @GetMapping
    public List<PlantImageResponse> list(@RequestParam(required = false) String parcelleId) {
        return service.listAll(parcelleId);
    }

    @GetMapping("/{id}")
    public PlantImageResponse getById(@PathVariable UUID id) {
        return service.getById(id);
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> downloadContent(@PathVariable UUID id) {
        PlantImageService.ImageBinary binary = service.getBinary(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, binary.contentType())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + binary.filename() + "\"")
                .body(binary.content());
    }
}
