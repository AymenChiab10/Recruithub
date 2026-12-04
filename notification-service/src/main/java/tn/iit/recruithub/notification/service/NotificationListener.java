package tn.iit.recruithub.notification.service;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.iit.recruithub.notification.dto.DomainEvent;

@Component
public class NotificationListener {
    private final NotificationProcessingService processingService;

    public NotificationListener(NotificationProcessingService processingService) {
        this.processingService = processingService;
    }

    @RabbitListener(queues = "${recruithub.events.queue}")
    public void onEvent(DomainEvent event) {
        processingService.process(event);
    }
}
