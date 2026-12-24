package ma.emsi.olv2.review.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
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
    public Queue diagnosticDlq(@Value("${olv2.messaging.dlq-diagnostic-disponible}") String dlq) {
        return QueueBuilder.durable(dlq).build();
    }

    @Bean
    public Queue diagnosticQueue(
            @Value("${olv2.messaging.queue-diagnostic-disponible}") String queue,
            @Value("${olv2.messaging.dlq-diagnostic-disponible}") String dlq
    ) {
        return QueueBuilder.durable(queue)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", dlq)
                .build();
    }

    @Bean
    public Binding diagnosticBinding(
            Queue diagnosticQueue,
            TopicExchange olv2Exchange,
            @Value("${olv2.messaging.routing-key-diagnostic-disponible}") String routingKey
    ) {
        return BindingBuilder.bind(diagnosticQueue).to(olv2Exchange).with(routingKey);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        return template;
    }
}
