package br.org.edu.ifrn.LojaCarro.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.log.rabbit.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitLogConfig {

    @Bean
    public Queue filaLogs(@Value("${app.log.queue:logs.novocar}") String fila) {
        return QueueBuilder.durable(fila).build();
    }

    @Bean
    public DirectExchange exchangeLogs(@Value("${app.log.exchange:logs.exchange}") String exchange) {
        return new DirectExchange(exchange, true, false);
    }

    @Bean
    public Binding bindingLogs(Queue filaLogs, DirectExchange exchangeLogs,
                               @Value("${app.log.routing-key:logs}") String routingKey) {
        return BindingBuilder.bind(filaLogs).to(exchangeLogs).with(routingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
