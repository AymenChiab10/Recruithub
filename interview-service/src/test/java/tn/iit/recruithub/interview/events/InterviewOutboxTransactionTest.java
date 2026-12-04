package tn.iit.recruithub.interview.events;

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
import tn.iit.recruithub.interview.dto.DomainEvent;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class InterviewOutboxTransactionTest {
    @Autowired
    private OutboxEventRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void outboxRowsCommitOrRollBackWithTheOwningBusinessTransaction() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        InterviewOutboxWriter writer = new InterviewOutboxWriter(
                repository, new ObjectMapper().findAndRegisterModules());

        transaction.executeWithoutResult(status -> writer.enqueue(event(), "interview-1"));
        assertEquals(1, repository.count());

        transaction.executeWithoutResult(status -> {
            writer.enqueue(event(), "interview-2");
            status.setRollbackOnly();
        });

        assertEquals(1, repository.count());
    }

    private DomainEvent event() {
        return new DomainEvent(UUID.randomUUID().toString(), "interview.created", Instant.now(),
                1L, 2L, "candidate@example.test", "Created", "Interview created");
    }
}
