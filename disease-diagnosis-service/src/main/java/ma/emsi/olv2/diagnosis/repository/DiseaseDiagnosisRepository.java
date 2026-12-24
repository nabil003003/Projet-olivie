package ma.emsi.olv2.diagnosis.repository;

import ma.emsi.olv2.diagnosis.entity.DiseaseDiagnosis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DiseaseDiagnosisRepository extends JpaRepository<DiseaseDiagnosis, UUID> {
    List<DiseaseDiagnosis> findAllByOrderByCreatedAtDesc();
}
