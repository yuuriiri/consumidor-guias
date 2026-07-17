package cl.duoc.consumidor.controllers;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.consumidor.dto.GuiaMessageDTO;
import cl.duoc.consumidor.models.GuiaProcesada;
import cl.duoc.consumidor.services.ConsumidorService;
import lombok.RequiredArgsConstructor;

/**
 * Controlador del microservicio Consumidor.
 *
 * El consumo de la cola principal es AUTOMATICO via @RabbitListener.
 * Este controller solo expone endpoints de consulta.
 *
 * Endpoints:
 *   GET /api/consumidor/procesadas -> Guias procesadas exitosamente (guardadas en BD).
 *   GET /api/consumidor/dlq        -> Mensajes que fallaron y estan en la DLQ.
 */
@RestController
@RequestMapping("/api/consumidor")
@RequiredArgsConstructor
public class ConsumidorController {

    private final ConsumidorService consumidorService;

    /**
     * Lista todas las guias procesadas exitosamente y guardadas en la BD.
     */
    @GetMapping("/procesadas")
    public ResponseEntity<List<GuiaProcesada>> listarProcesadas() {
        return ResponseEntity.ok(consumidorService.obtenerTodas());
    }

    /**
     * Lee y muestra los mensajes que estan en la DLQ (mensajes rechazados).
     * RabbitMQ los puso ahi automaticamente cuando el consumidor hizo NACK.
     */
    @GetMapping("/dlq")
    public ResponseEntity<List<GuiaMessageDTO>> verDlq() {
        List<GuiaMessageDTO> mensajes = consumidorService.leerDlq();

        if (mensajes.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(mensajes);
    }
}