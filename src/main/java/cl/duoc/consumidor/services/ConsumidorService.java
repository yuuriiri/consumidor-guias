package cl.duoc.consumidor.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;

import cl.duoc.consumidor.config.RabbitMQConfig;
import cl.duoc.consumidor.dto.GuiaMessageDTO;
import cl.duoc.consumidor.models.GuiaProcesada;
import cl.duoc.consumidor.repositories.GuiaProcesadaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Servicio consumidor con @RabbitListener.
 *
 * - Escucha la cola principal automaticamente.
 * - Si el procesamiento falla, lanza una excepcion.
 * - Spring AMQP envia un NACK (con requeue=false).
 * - RabbitMQ redirige el mensaje a la DLQ automaticamente.
 *
 * Para simular un error en el video: crear una guia con
 * transportista que contenga "ERROR" (ej: "TRANSPORTISTA-ERROR").
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConsumidorService {

    private final GuiaProcesadaRepository repository;
    private final RabbitTemplate rabbitTemplate;

    /**
     * CONSUMO AUTOMATICO desde la cola principal.
     * Si el procesamiento falla, la excepcion causa un NACK
     * y RabbitMQ mueve el mensaje a la DLQ automaticamente.
     */
    @RabbitListener(queues = RabbitMQConfig.COLA_PRINCIPAL)
    public void procesarMensaje(GuiaMessageDTO mensaje) {
        log.info(">>> [Consumidor] Mensaje recibido de cola principal - Guia: {}", mensaje.getNumeroGuia());

        // Simular error: si el transportista contiene "ERROR", falla el procesamiento
        if (mensaje.getTransportista() != null &&
                mensaje.getTransportista().toUpperCase().contains("ERROR")) {
            log.error(">>> [Consumidor] ERROR al procesar guia: {} - Transportista invalido: {}",
                    mensaje.getNumeroGuia(), mensaje.getTransportista());
            // Al lanzar la excepcion, Spring AMQP envia NACK -> RabbitMQ mueve a DLQ
            throw new RuntimeException("Error al procesar: transportista invalido - " + mensaje.getTransportista());
        }

        // Procesamiento exitoso: guardar en la tabla guias_procesadas
        GuiaProcesada procesada = GuiaProcesada.builder()
                .guiaIdOriginal(mensaje.getGuiaId())
                .numeroGuia(mensaje.getNumeroGuia())
                .transportista(mensaje.getTransportista())
                .fechaDespacho(mensaje.getFechaDespacho())
                .estado(mensaje.getEstado())
                .creadoEnOrigen(mensaje.getCreadoEn())
                .procesadoEn(LocalDateTime.now())
                .build();

        repository.save(procesada);
        log.info(">>> [Consumidor] Guia procesada y guardada: {}", mensaje.getNumeroGuia());
    }

    /**
     * Retorna todas las guias procesadas exitosamente.
     */
    public List<GuiaProcesada> obtenerTodas() {
        return repository.findAll();
    }

    /**
     * Lee los mensajes que estan en la DLQ (para revision/monitoreo).
     * Usa pull manual (receiveAndConvert) porque la DLQ no tiene listener.
     */
    public List<GuiaMessageDTO> leerDlq() {
        List<GuiaMessageDTO> mensajesDlq = new ArrayList<>();

        GuiaMessageDTO mensaje;
        while ((mensaje = rabbitTemplate.receiveAndConvert(
                RabbitMQConfig.DLQ,
                new ParameterizedTypeReference<GuiaMessageDTO>() {})) != null) {

            log.warn(">>> [Consumidor] Mensaje leido de DLQ: Guia {} - Transportista: {}",
                    mensaje.getNumeroGuia(), mensaje.getTransportista());
            mensajesDlq.add(mensaje);
        }

        return mensajesDlq;
    }
}