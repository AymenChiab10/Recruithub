package tn.iit.recruithub.document.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.minio.MinioClient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import tn.iit.recruithub.document.model.StoredDocument;
import tn.iit.recruithub.document.repository.StoredDocumentRepository;

@ExtendWith(MockitoExtension.class)
class DocumentServiceAuthorizationTest {
    @Mock
    private StoredDocumentRepository repository;
    @Mock
    private RecruitmentApplicationClient recruitmentClient;
    @Mock
    private DocumentFileValidator validator;
    @Mock
    private MinioClient storageClient;
    @Mock
    private MinioClient presignClient;

    private DocumentService service;
    private StoredDocument document;

    @BeforeEach
    void setUp() {
        service = new DocumentService(repository, recruitmentClient, validator, storageClient, presignClient,
                "recruithub-private", 120);
        document = new StoredDocument();
        document.setId(UUID.randomUUID());
        document.setApplicationId(77L);
        document.setObjectKey(document.getId().toString());
    }

    @Test
    void candidateWithoutApplicationOwnershipCannotReadDocumentMetadata() {
        when(repository.findById(document.getId())).thenReturn(Optional.of(document));
        doThrow(new ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Not an application participant"))
                .when(recruitmentClient).verifyApplicationAccess(77L, "Bearer candidate-a-token");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.get(document.getId(), authentication("candidate-a-token")));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(recruitmentClient).verifyApplicationAccess(77L, "Bearer candidate-a-token");
        verify(repository, never()).findByApplicationIdOrderByUploadedAtDesc(77L);
    }

    private JwtAuthenticationToken authentication(String token) {
        Jwt jwt = Jwt.withTokenValue(token).header("alg", "none").subject("candidate-a")
                .claim("email", "candidate-a@example.test").claim("email_verified", true).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")));
    }
}
