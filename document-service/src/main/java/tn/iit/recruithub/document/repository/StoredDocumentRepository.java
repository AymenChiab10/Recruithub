package tn.iit.recruithub.document.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.iit.recruithub.document.model.StoredDocument;

public interface StoredDocumentRepository extends JpaRepository<StoredDocument, UUID> {
    List<StoredDocument> findByApplicationIdOrderByUploadedAtDesc(Long applicationId);
}
