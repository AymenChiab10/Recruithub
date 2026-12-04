package tn.iit.recruithub.notification.config;

import java.util.Map;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitEventsConfig {
    private static final String DEAD_LETTER_EXCHANGE = "recruithub.notifications.dlx";
    private static final String DEAD_LETTER_QUEUE = "recruithub.notifications.dlq";
    private static final String DEAD_LETTER_ROUTING_KEY = "notifications.dead";

    @Bean
    TopicExchange recruitHubEventsExchange(@Value("${recruithub.events.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    DirectExchange notificationsDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue notificationsQueue(@Value("${recruithub.events.queue}") String queue) {
        return new Queue(queue, true, false, false, Map.of(
                "x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                "x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY));
    }

    @Bean
    Queue notificationsDeadLetterQueue() {
        return new Queue(DEAD_LETTER_QUEUE, true);
    }

    @Bean
    Queue auditQueue(@Value("${recruithub.events.audit-queue}") String queue) {
        return new Queue(queue, true, false, false, Map.of("x-max-length", 1000));
    }

    @Bean
    Binding notificationsBinding(Queue notificationsQueue, TopicExchange recruitHubEventsExchange) {
        return BindingBuilder.bind(notificationsQueue).to(recruitHubEventsExchange).with("#");
    }

    @Bean
    Binding notificationsDeadLetterBinding(Queue notificationsDeadLetterQueue,
                                           DirectExchange notificationsDeadLetterExchange) {
        return BindingBuilder.bind(notificationsDeadLetterQueue)
                .to(notificationsDeadLetterExchange).with(DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    Binding auditBinding(Queue auditQueue, TopicExchange recruitHubEventsExchange) {
        return BindingBuilder.bind(auditQueue).to(recruitHubEventsExchange).with("#");
    }

    @Bean
    MessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
