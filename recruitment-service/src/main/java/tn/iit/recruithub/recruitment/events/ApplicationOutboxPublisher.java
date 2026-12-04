package tn.iit.recruithub.recruitment.events;

import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "recruithub.events.enabled", havingValue = "true")
public class ApplicationOutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(ApplicationOutboxPublisher.class);
    private static final long RETENTION_SECONDS = 30L * 24 * 60 * 60;

    private final OutboxEventRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final long confirmTimeoutMs;

    public ApplicationOutboxPublisher(OutboxEventRepository repository, RabbitTemplate rabbitTemplate,
                                      @Value("${recruithub.events.exchange}") String exchange,
                                      @Value("${recruithub.events.confirm-timeout-ms:5000}") long confirmTimeoutMs) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.confirmTimeoutMs = confirmTimeoutMs;
    }

    @Scheduled(fixedDelayString = "${recruithub.events.poll-delay-ms:1000}")
    public void publishPending() {
        repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc().forEach(this::publish);
    }

    @Scheduled(cron = "${recruithub.events.cleanup-cron:0 0 3 * * *}")
    public void cleanPublishedEvents() {
        repository.deleteByPublishedAtBefore(Instant.now().minusSeconds(RETENTION_SECONDS));
    }

    private void publish(OutboxEvent event) {
        event.setAttempts(event.getAttempts() + 1);
        repository.saveAndFlush(event);
        CorrelationData correlation = new CorrelationData(event.getEventId().toString());
        try {
            rabbitTemplate.convertAndSend(exchange, event.getType(), event.getPayload(), correlation);
            CorrelationData.Confirm confirm = correlation.getFuture().get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
            if (!confirm.isAck()) {
                throw new AmqpException("RabbitMQ rejected event: " + confirm.getReason());
            }
            if (correlation.getReturned() != null) {
                throw new AmqpException("RabbitMQ returned an unroutable event");
            }
            event.setPublishedAt(Instant.now());
            repository.save(event);
        } catch (AmqpException | ExecutionException | TimeoutException exception) {
            log.warn("Outbox event {} remains unpublished after attempt {}",
                    event.getEventId(), event.getAttempts(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while awaiting RabbitMQ confirmation for event {}", event.getEventId(), exception);
        }
    }
}
