package tn.iit.recruithub.recruitment.events;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "recruithub.events.enabled", havingValue = "true")
public class RabbitEventsConfig {
    @Bean
    TopicExchange recruitHubEventsExchange(@Value("${recruithub.events.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    MessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
