package tn.iit.recruithub.recruitment.events;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ApplicationOutboxTransactionTest {
    @Autowired
    private OutboxEventRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void outboxRowsCommitOrRollBackWithTheOwningBusinessTransaction() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        ApplicationOutboxWriter writer = new ApplicationOutboxWriter(
                repository, new ObjectMapper().findAndRegisterModules());

        transaction.executeWithoutResult(status -> writer.enqueue(event(), "application-1"));
        assertEquals(1, repository.count());

        transaction.executeWithoutResult(status -> {
            writer.enqueue(event(), "application-2");
            status.setRollbackOnly();
        });

        assertEquals(1, repository.count());
    }

    private DomainEvent event() {
        return new DomainEvent(UUID.randomUUID().toString(), "application.created", Instant.now(),
                1L, null, "candidate@example.test", "Created", "Application created");
    }
}
