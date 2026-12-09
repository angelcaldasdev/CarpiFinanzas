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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Decide qué hacer con cada mensaje que llega: texto, nota de voz o foto.
 * Se procesa en segundo plano porque Meta exige que le respondamos "200 OK" en segundos,
 * y la IA puede tardar más.
 */
@Service
public class ProcesadorMensajes {

    private static final Logger log = LoggerFactory.getLogger(ProcesadorMensajes.class);

    private final AsistenteFinanzas asistente;
    private final WhatsAppCliente whatsapp;
    private final List<String> numerosPermitidos;

    /** Meta puede reenviar un mismo mensaje; guardamos los ids para no procesarlo dos veces. */
    private final Set<String> idsProcesados = ConcurrentHashMap.newKeySet();
    private final ExecutorService ejecutor = Executors.newFixedThreadPool(4);

    public ProcesadorMensajes(AsistenteFinanzas asistente,
                              WhatsAppCliente whatsapp,
                              @Value("${carpi.numeros-permitidos}") List<String> numerosPermitidos) {
        this.asistente = asistente;
        this.whatsapp = whatsapp;
        this.numerosPermitidos = numerosPermitidos;
    }

    /** Recibe el JSON completo del webhook y lanza el procesamiento de cada mensaje. */
    public void procesarAsincrono(JsonNode cuerpo) {
        JsonNode mensajes = cuerpo.path("entry").path(0).path("changes").path(0).path("value").path("messages");
        if (!mensajes.isArray() || mensajes.isEmpty()) {
            return; // Es otro tipo de aviso (ej. "mensaje entregado"), lo ignoramos
        }
        for (JsonNode mensaje : mensajes) {
            ejecutor.submit(() -> procesarMensaje(mensaje));
        }
    }

    private void procesarMensaje(JsonNode mensaje) {
        String telefono = mensaje.path("from").asText();
        String idMensaje = mensaje.path("id").asText();

        if (!idsProcesados.add(idMensaje)) {
            return; // ya lo procesamos
        }
        if (!numerosPermitidos.contains(telefono)) {
            log.warn("Mensaje ignorado de un número no autorizado: {}", telefono);
            return;
        }

        try {
            String tipo = mensaje.path("type").asText();
            String respuesta = switch (tipo) {
                case "text" -> asistente.conversar(telefono, mensaje.path("text").path("body").asText(), null, null);
                case "audio" -> manejarAudio(telefono, mensaje);
                case "image" -> manejarImagen(telefono, mensaje);
                default -> "Por ahora solo entiendo texto, notas de voz y fotos de facturas 🦫";
            };
            whatsapp.enviarTexto(telefono, respuesta);
        } catch (Exception e) {
            log.error("Error procesando el mensaje {}", idMensaje, e);
            whatsapp.enviarTexto(telefono, "Ups, tuve un problema procesando tu mensaje 🦫 Intenta de nuevo.");
        }
    }

    /** Nota de voz -> Gemini escucha el audio directamente y ejecuta la acción correspondiente. */
    private String manejarAudio(String telefono, JsonNode mensaje) {
        ArchivoMedia audio = whatsapp.descargarMedia(mensaje.path("audio").path("id").asText());
        String mime = (audio.tipoMime() == null || audio.tipoMime().isBlank()) ? "audio/ogg" : audio.tipoMime();
        String instruccion = "El usuario envió esta nota de voz por WhatsApp. Escúchala y atiende su pedido (registrar gasto, ingreso o consultar saldo).";

        return asistente.conversar(telefono, instruccion, audio.contenido(), mime);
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