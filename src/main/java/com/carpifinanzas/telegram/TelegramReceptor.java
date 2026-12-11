package com.carpifinanzas.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Pregunta a Telegram, una y otra vez, si hay mensajes nuevos ("long polling").
 * Así no necesitas ngrok ni una dirección pública.
 *
 * Esta clase se puede apagar con la propiedad carpi.telegram-activo=false.
 * - En Render la propiedad NO existe: matchIfMissing = true hace que el bot SÍ escuche.
 * - En tu PC la defines en false (en config/application.properties): así puedes probar el
 *   dashboard sin que dos copias del bot usen el mismo token (Telegram respondería error 409).
 */
@Component
@ConditionalOnProperty(name = "carpi.telegram-activo", havingValue = "true", matchIfMissing = true)
public class TelegramReceptor {

    private static final Logger log = LoggerFactory.getLogger(TelegramReceptor.class);

    private final TelegramCliente telegram;
    private final ProcesadorTelegram procesador;
    private volatile boolean activo = true;

    public TelegramReceptor(TelegramCliente telegram, ProcesadorTelegram procesador) {
        this.telegram = telegram;
        this.procesador = procesador;
    }

    /** Se ejecuta cuando la aplicación ya terminó de arrancar. */
    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        Thread hilo = new Thread(this::escucharMensajes, "telegram-escucha");
        hilo.setDaemon(true);
        hilo.start();
        log.info("CarpiFinanzas escuchando mensajes de Telegram...");
    }

    @PreDestroy
    public void detener() {
        activo = false;
    }

    private void escucharMensajes() {
        long siguienteOffset = 0; // le dice a Telegram "ya procesé hasta aquí"

        while (activo) {
            try {
                JsonNode respuesta = telegram.obtenerActualizaciones(siguienteOffset);

                for (JsonNode actualizacion : respuesta.path("result")) {
                    siguienteOffset = actualizacion.path("update_id").asLong() + 1;
                    try {
                        procesador.procesar(actualizacion);
                    } catch (Exception e) {
                        log.error("Error procesando una actualización: {}", e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("No se pudo consultar Telegram ({}). Reintentando en 5 segundos", e.getMessage());
                pausar(5000);
            }
        }
    }

    private void pausar(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            activo = false;
        }
    }
}