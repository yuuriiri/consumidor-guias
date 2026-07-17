package cl.duoc.consumidor.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultClassMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import cl.duoc.consumidor.dto.GuiaMessageDTO;

/**
 * Configuracion de RabbitMQ para el microservicio Consumidor.
 *
 * Declara la misma cola principal y DLQ que el productor.
 * Configura el ClassMapper para deserializar mensajes entre packages distintos.
 *
 * Cuando el @RabbitListener lanza una excepcion, Spring AMQP envia un NACK
 * y RabbitMQ redirige automaticamente el mensaje a la DLQ gracias a los
 * argumentos x-dead-letter-exchange configurados en la cola principal.
 */
@Configuration
public class RabbitMQConfig {

    // Cola principal (mismos nombres que el productor)
    public static final String COLA_PRINCIPAL = "cola.guias.principal";
    public static final String EXCHANGE = "guias.exchange";
    public static final String ROUTING_KEY = "guia.principal";

    // Dead Letter Queue
    public static final String DLQ = "cola.guias.dlq";
    public static final String DLX_EXCHANGE = "guias.dlx.exchange";
    public static final String DLX_ROUTING_KEY = "guia.dlq";

    // ---------- Cola principal con argumentos DLX ----------

    @Bean
    public Queue colaPrincipal() {
        return QueueBuilder.durable(COLA_PRINCIPAL)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLX_ROUTING_KEY)
                .build();
    }

    @Bean
    public DirectExchange exchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    public Binding bindingPrincipal(Queue colaPrincipal, DirectExchange exchange) {
        return BindingBuilder.bind(colaPrincipal).to(exchange).with(ROUTING_KEY);
    }

    // ---------- DLQ y su exchange ----------

    @Bean
    public Queue colaDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE);
    }

    @Bean
    public Binding bindingDlq(Queue colaDlq, DirectExchange dlxExchange) {
        return BindingBuilder.bind(colaDlq).to(dlxExchange).with(DLX_ROUTING_KEY);
    }

    // ---------- ClassMapper + Conversor JSON ----------

    @Bean
    public DefaultClassMapper classMapper() {
        DefaultClassMapper classMapper = new DefaultClassMapper();
        classMapper.setTrustedPackages("*");
        Map<String, Class<?>> idClassMapping = new HashMap<>();
        idClassMapping.put("cl.duoc.transportista.dto.GuiaMessageDTO", GuiaMessageDTO.class);
        classMapper.setIdClassMapping(idClassMapping);
        return classMapper;
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        converter.setClassMapper(classMapper());
        return converter;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}