package com.carpifinanzas.whatsapp;

import com.carpifinanzas.servicio.AsistenteFinanzas;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;

/**
 * Decide qué hacer con cada mensaje que llega: texto, nota de voz o foto.
 * Se procesa en segundo plano porque Meta exige que le respondamos "200 OK" en segundos,
 * y la IA puede tardar más.
 *
 * Escribe en la consola cada paso (recibido, respuesta de la IA, envío) para saber
 * exactamente dónde se detiene si algo falla.
 */
@Service
public class ProcesadorMensajes {

    private static final Logger log = LoggerFactory.getLogger(ProcesadorMensajes.class);

    private final AsistenteFinanzas asistente;
    private final WhatsAppCliente whatsapp;
    private final OpenAiAudioTranscriptionModel modeloTranscripcion;
    private final List<String> numerosPermitidos;

    /** Meta puede reenviar un mismo mensaje; guardamos los ids para no procesarlo dos veces. */
    private final Set<String> idsProcesados = ConcurrentHashMap.newKeySet();

    /** Hilos en segundo plano para no hacer esperar a Meta. */
    private final ExecutorService ejecutor = Executors.newFixedThreadPool(4);

    public ProcesadorMensajes(AsistenteFinanzas asistente,
                              WhatsAppCliente whatsapp,
                              OpenAiAudioTranscriptionModel modeloTranscripcion,
                              @Value("${carpi.numeros-permitidos}") List<String> numerosPermitidos) {
        this.asistente = asistente;
        this.whatsapp = whatsapp;
        this.modeloTranscripcion = modeloTranscripcion;
        this.numerosPermitidos = numerosPermitidos;
    }

    /** Recibe el JSON completo del webhook y lanza el procesamiento de cada mensaje. */
    /** Recibe el JSON completo del webhook y lanza el procesamiento de cada mensaje. */
    public void procesarAsincrono(JsonNode cuerpo) {
        log.info("Webhook recibido de Meta");

        JsonNode valor = cuerpo.path("entry").path(0).path("changes").path(0).path("value");

        // Avisos de estado: Meta nos dice si el mensaje que enviamos se entregó o falló
        JsonNode estados = valor.path("statuses");
        if (estados.isArray() && !estados.isEmpty()) {
            for (JsonNode estado : estados) {
                log.info("Estado del mensaje enviado: {} (destinatario: {})",
                        estado.path("status").asText(), estado.path("recipient_id").asText());
                if (estado.has("errors")) {
                    log.error("Meta no pudo entregar el mensaje: {}", estado.path("errors").toString());
                }
            }
            return;
        }

        JsonNode mensajes = valor.path("messages");
        if (!mensajes.isArray() || mensajes.isEmpty()) {
            log.info("El aviso no trae mensajes ni estados; se ignora");
            return;
        }

        for (JsonNode mensaje : mensajes) {
            ejecutor.submit(() -> {
                try {
                    procesarMensaje(mensaje);
                } catch (Throwable fallo) {
                    // submit() se traga los errores en silencio; aquí obligamos a que se vean
                    log.error("Fallo inesperado procesando un mensaje", fallo);
                }
            });
        }
    }

    private void procesarMensaje(JsonNode mensaje) {
        String telefono = mensaje.path("from").asText();
        String idMensaje = mensaje.path("id").asText();
        String tipo = mensaje.path("type").asText();
        log.info("Mensaje recibido de {} (tipo: {})", telefono, tipo);

        if (!idsProcesados.add(idMensaje)) {
            log.info("Mensaje repetido, se ignora");
            return;
        }
        if (!numerosPermitidos.contains(telefono)) {
            log.warn("Mensaje ignorado: el número {} no está en carpi.numeros-permitidos", telefono);
            return;
        }

        try {
            String respuesta = switch (tipo) {
                case "text" -> asistente.conversar(telefono, mensaje.path("text").path("body").asText(), null, null);
                case "audio" -> manejarAudio(telefono, mensaje);
                case "image" -> manejarImagen(telefono, mensaje);
                default -> "Por ahora solo entiendo texto, notas de voz y fotos de facturas 🦫";
            };
            log.info("Respuesta de la IA: {}", respuesta);

            whatsapp.enviarTexto(telefono, respuesta);
            log.info("Respuesta enviada a WhatsApp correctamente");
        } catch (Exception e) {
            log.error("Error procesando el mensaje {}", idMensaje, e);
            try {
                whatsapp.enviarTexto(telefono, "Ups, tuve un problema procesando tu mensaje 🦫 Intenta de nuevo.");
            } catch (Exception errorAlAvisar) {
                // Si también falla el aviso (por ejemplo, token vencido), solo lo registramos
                log.error("Tampoco se pudo avisar al usuario por WhatsApp", errorAlAvisar);
            }
        }
    }

    /**
     * Nota de voz -> texto (Whisper en Groq) -> misma lógica que un mensaje escrito.
     * El modelo de chat de Groq solo entiende texto, por eso primero transcribimos.
     */
    private String manejarAudio(String telefono, JsonNode mensaje) {
        ArchivoMedia audio = whatsapp.descargarMedia(mensaje.path("audio").path("id").asText());

        // El servicio de transcripción necesita un nombre de archivo con extensión;
        // las notas de voz de WhatsApp son .ogg
        ByteArrayResource recurso = new ByteArrayResource(audio.contenido()) {
            @Override
            public String getFilename() {
                return "nota-de-voz.ogg";
            }
        };
        String textoTranscrito = modeloTranscripcion.transcribe(recurso);
        log.info("Nota de voz transcrita: {}", textoTranscrito);

        return asistente.conversar(telefono, textoTranscrito, null, null);
    }

    /** Foto de factura -> el modelo "ve" la imagen y registra los gastos. */
    private String manejarImagen(String telefono, JsonNode mensaje) {
        JsonNode datosImagen = mensaje.path("image");
        ArchivoMedia imagen = whatsapp.descargarMedia(datosImagen.path("id").asText());

        String pieDeFoto = datosImagen.path("caption").asText("");
        String texto = "El usuario envió una foto de una factura o boleta. Lee los montos y registra los gastos. "
                + (pieDeFoto.isBlank() ? "" : "Nota del usuario: " + pieDeFoto);

        return asistente.conversar(telefono, texto, imagen.contenido(), imagen.tipoMime());
    }
}