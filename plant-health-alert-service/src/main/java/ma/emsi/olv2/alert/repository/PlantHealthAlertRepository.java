package ma.emsi.olv2.alert.repository;

import ma.emsi.olv2.alert.entity.PlantHealthAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlantHealthAlertRepository extends JpaRepository<PlantHealthAlert, UUID> {
    Optional<PlantHealthAlert> findByDiagnosisId(UUID diagnosisId);
    List<PlantHealthAlert> findAllByOrderByPriorityScoreDescCreatedAtDesc();
    List<PlantHealthAlert> findByParcelleIdOrderByPriorityScoreDescCreatedAtDesc(String parcelleId);
}
