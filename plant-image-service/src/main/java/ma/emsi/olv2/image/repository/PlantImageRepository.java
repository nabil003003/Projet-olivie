package ma.emsi.olv2.image.repository;

import ma.emsi.olv2.image.entity.PlantImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlantImageRepository extends JpaRepository<PlantImage, UUID> {
    List<PlantImage> findAllByOrderByCreatedAtDesc();
    List<PlantImage> findByParcelleIdOrderByCreatedAtDesc(String parcelleId);
}
