package tn.iit.recruithub.notification.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;

class RabbitEventsConfigTest {
    @Test
    void notificationQueueRoutesRejectedMessagesToDeadLetterQueue() {
        Queue queue = new RabbitEventsConfig().notificationsQueue("recruithub.notifications");

        assertEquals("recruithub.notifications.dlx",
                queue.getArguments().get("x-dead-letter-exchange"));
        assertEquals("notifications.dead",
                queue.getArguments().get("x-dead-letter-routing-key"));
    }
}
