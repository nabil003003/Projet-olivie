package ma.emsi.olv2.image.service;

import ma.emsi.olv2.image.dto.PlantImageResponse;
import ma.emsi.olv2.image.entity.PlantImage;
import ma.emsi.olv2.image.repository.PlantImageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

@Service
public class PlantImageService {

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of("image/jpeg", "image/png", "image/jpg");

    private final PlantImageRepository repository;
    private final ImageQualityAnalyzer qualityAnalyzer;
    private final MinioStorageService storageService;

    public PlantImageService(
            PlantImageRepository repository,
            ImageQualityAnalyzer qualityAnalyzer,
            MinioStorageService storageService
    ) {
        this.repository = repository;
        this.qualityAnalyzer = qualityAnalyzer;
        this.storageService = storageService;
    }

    @Transactional
    public PlantImageResponse uploadImage(
            MultipartFile file,
            String parcelleId,
            String variete,
            String organe,
            double surfaceM2,
            String uploadedBy
    ) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Le fichier image est obligatoire.");
        }
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!ALLOWED_MIME_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Format non supporté (" + contentType + "). Utilisez JPEG ou PNG.");
        }
        if (surfaceM2 <= 0) {
            throw new IllegalArgumentException("La surface de la parcelle doit être strictement positive.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Impossible de lire le fichier uploadé.", e);
        }

        ImageQualityAnalyzer.QualityReport report = qualityAnalyzer.analyze(bytes);

        String extension = contentType.contains("png") ? ".png" : ".jpg";
        String objectKey = parcelleId + "/" + UUID.randomUUID() + extension;
        storageService.upload(objectKey, bytes, contentType);

        PlantImage entity = new PlantImage();
        entity.setParcelleId(parcelleId);
        entity.setVariete(variete);
        entity.setOrgane(organe.toUpperCase());
        entity.setSurfaceM2(surfaceM2);
        entity.setOriginalFilename(file.getOriginalFilename() != null ? file.getOriginalFilename() : "image" + extension);
        entity.setContentType(contentType);
        entity.setFileSizeBytes(bytes.length);
        entity.setMinioObjectKey(objectKey);
        entity.setWidth(report.width());
        entity.setHeight(report.height());
        entity.setBlurScore(report.blurScore());
        entity.setBrightnessScore(report.brightnessScore());
        entity.setQualityScore(report.qualityScore());
        entity.setImageInexploitable(report.imageInexploitable());
        entity.setRejectionReason(report.rejectionReason());
        entity.setUploadedBy(uploadedBy);

        PlantImage saved = repository.save(entity);
        return PlantImageResponse.from(saved, storageService.getBucket());
    }

    public List<PlantImageResponse> listAll(String parcelleId) {
        List<PlantImage> images = (parcelleId != null && !parcelleId.isBlank())
                ? repository.findByParcelleIdOrderByCreatedAtDesc(parcelleId)
                : repository.findAllByOrderByCreatedAtDesc();
        return images.stream()
                .map(img -> PlantImageResponse.from(img, storageService.getBucket()))
                .toList();
    }

    public PlantImageResponse getById(UUID id) {
        PlantImage img = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Image introuvable : " + id));
        return PlantImageResponse.from(img, storageService.getBucket());
    }

    public ImageBinary getBinary(UUID id) {
        PlantImage img = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Image introuvable : " + id));
        byte[] content = storageService.download(img.getMinioObjectKey());
        return new ImageBinary(content, img.getContentType(), img.getOriginalFilename());
    }

    public record ImageBinary(byte[] content, String contentType, String filename) {}
}
