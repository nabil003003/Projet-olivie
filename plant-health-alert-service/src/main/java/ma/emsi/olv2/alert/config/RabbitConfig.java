package ma.emsi.olv2.alert.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange olv2Exchange(@Value("${olv2.messaging.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue alertDlq(@Value("${olv2.messaging.dlq-diagnostic-confirme}") String dlq) {
        return QueueBuilder.durable(dlq).build();
    }

    @Bean
    public Queue alertQueue(
            @Value("${olv2.messaging.queue-diagnostic-confirme}") String queue,
            @Value("${olv2.messaging.dlq-diagnostic-confirme}") String dlq
    ) {
        return QueueBuilder.durable(queue)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", dlq)
                .build();
    }

    @Bean
    public Binding alertBinding(
            Queue alertQueue,
            TopicExchange olv2Exchange,
            @Value("${olv2.messaging.routing-key-diagnostic-confirme}") String routingKey
    ) {
        return BindingBuilder.bind(alertQueue).to(olv2Exchange).with(routingKey);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
