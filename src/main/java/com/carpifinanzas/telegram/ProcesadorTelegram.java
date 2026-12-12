package com.carpifinanzas.telegram;

import com.carpifinanzas.dashboard.PanelTokenServicio;
import com.carpifinanzas.repositorio.MovimientoRepositorio;
import com.carpifinanzas.servicio.AsistenteFinanzas;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;

/**
 * Decide qué hacer con cada mensaje de Telegram: texto, nota de voz o foto.
 * Se procesa uno a uno y en orden (así "tengo 500" siempre se registra antes que "gasté 5").
 *
 * Comandos que entiende sin pasar por la IA (con o sin "/"):
 *  - panel      -> enlace temporal a tu dashboard
 *  - reiniciar  -> borra todos tus movimientos (pide confirmar escribiendo CONFIRMAR)
 */
@Service
public class ProcesadorTelegram {

    private static final Logger log = LoggerFactory.getLogger(ProcesadorTelegram.class);

    private final AsistenteFinanzas asistente;
    private final TelegramCliente telegram;
    private final OpenAiAudioTranscriptionModel modeloTranscripcion;
    private final PanelTokenServicio panel;
    private final MovimientoRepositorio repositorio;
    private final List<String> usuariosPermitidos;

    /** Personas que pidieron "reiniciar" y todavía deben confirmar. */
    private final Set<String> reinicioPendiente = ConcurrentHashMap.newKeySet();

    public ProcesadorTelegram(AsistenteFinanzas asistente,
                              TelegramCliente telegram,
                              OpenAiAudioTranscriptionModel modeloTranscripcion,
                              PanelTokenServicio panel,
                              MovimientoRepositorio repositorio,
                              @Value("${carpi.telegram-usuarios-permitidos}") List<String> usuariosPermitidos) {
        this.asistente = asistente;
        this.telegram = telegram;
        this.modeloTranscripcion = modeloTranscripcion;
        this.panel = panel;
        this.repositorio = repositorio;
        this.usuariosPermitidos = usuariosPermitidos;
    }

    /** Procesa una "actualización" de Telegram (un mensaje nuevo). */
    public void procesar(JsonNode actualizacion) {
        JsonNode mensaje = actualizacion.path("message");
        if (mensaje.isMissingNode()) {
            log.info("La actualización no trae un mensaje nuevo; se ignora");
            return;
        }

        long chatId = mensaje.path("chat").path("id").asLong();
        String usuarioId = mensaje.path("from").path("id").asText();
        log.info("Mensaje recibido del usuario de Telegram {}", usuarioId);

        // Filtro de seguridad: solo los usuarios autorizados pueden usar el bot (beta por invitación)
        if (!usuariosPermitidos.contains(usuarioId)) {
            log.warn("Usuario no autorizado: {}", usuarioId);
            telegram.enviarTexto(chatId, "CarpiFinanzas está en beta privada 🦫 Si quieres probarlo, "
                    + "escríbele a Angel y pásale este número para que te dé acceso: " + usuarioId);
            return;
        }

        // Clave con la que se guardan tus datos. El prefijo evita mezclarlos con los de WhatsApp.
        String claveUsuario = "tg-" + usuarioId;

        try {
            String respuesta;
            if (mensaje.has("text")) {
                String texto = mensaje.path("text").asText();
                // Para comparar comandos: sin "/", sin espacios, en minúscula
                String comando = texto.trim().toLowerCase().replace("/", "");

                // "panel": no pasa por la IA ni se escribe en los logs (el enlace es privado)
                if (comando.equals("panel") || comando.startsWith("panel@")) {
                    reinicioPendiente.remove(claveUsuario);
                    enviarEnlacePanel(chatId, claveUsuario);
                    return;
                }

                // "reiniciar": primero pide confirmación
                if (comando.equals("reiniciar") || comando.startsWith("reiniciar@") || comando.equals("borrar todo")) {
                    reinicioPendiente.add(claveUsuario);
                    telegram.enviarTexto(chatId, "⚠️ Vas a borrar TODOS tus movimientos (ingresos y gastos). "
                            + "No se puede deshacer.\nSi estás seguro, escribe: CONFIRMAR\n"
                            + "(Cualquier otro mensaje cancela.)");
                    return;
                }

                // "confirmar": solo cuenta si es el mensaje inmediatamente posterior a "reiniciar"
                if (comando.equals("confirmar") && reinicioPendiente.remove(claveUsuario)) {
                    int borrados = repositorio.borrarTodo(claveUsuario);
                    log.info("El usuario {} reinició su registro ({} movimientos borrados)", claveUsuario, borrados);
                    telegram.enviarTexto(chatId, "Listo 🦫 Borré " + borrados
                            + " movimientos. Empezamos desde cero: cuéntame tu primer ingreso o gasto.");
                    return;
                }
                reinicioPendiente.remove(claveUsuario); // cualquier otro mensaje cancela el reinicio

                respuesta = comando.equals("start")
                        ? "¡Hola! Soy CarpiFinanzas 🦫 Cuéntame tus gastos e ingresos, por ejemplo: "
                          + "\"hoy compré pan por 2 soles\" o \"¿cuánto tengo ahora?\". También entiendo notas de voz. "
                          + "Escribe panel para ver tu dashboard."
                        : asistente.conversar(claveUsuario, texto, null, null);
            } else if (mensaje.has("voice")) {
                respuesta = manejarVoz(claveUsuario, mensaje);
            } else if (mensaje.has("photo")) {
                respuesta = manejarFoto(claveUsuario, mensaje);
            } else {
                respuesta = "Por ahora solo entiendo texto, notas de voz y fotos de facturas 🦫";
            }

            // Sin formato especial: quitamos los asteriscos de Markdown para que no se vean sueltos
            respuesta = respuesta.replace("*", "");
            log.info("Respuesta de la IA: {}", respuesta);

            telegram.enviarTexto(chatId, respuesta);
            log.info("Respuesta enviada a Telegram correctamente");
        } catch (Exception e) {
            log.error("Error procesando el mensaje: {}", e.getMessage());
            try {
                telegram.enviarTexto(chatId, "Ups, tuve un problema procesando tu mensaje 🦫 Intenta de nuevo.");
            } catch (Exception errorAlAvisar) {
                log.error("Tampoco se pudo avisar al usuario: {}", errorAlAvisar.getMessage());
            }
        }
    }

    /** Le envía a la persona su enlace temporal al panel con sus datos reales. */
    private void enviarEnlacePanel(long chatId, String claveUsuario) {
        String enlace = panel.generarEnlace(claveUsuario);
        telegram.enviarTexto(chatId, "Aquí está tu panel 🦫📊\n" + enlace
                + "\n\nEs personal: no lo compartas. Vence en 60 minutos; si caduca, escríbeme panel otra vez.");
        log.info("Enlace del panel enviado al usuario {}", claveUsuario); // el enlace NO se registra
    }

    /** Nota de voz -> texto (Whisper en Groq) -> misma lógica que un mensaje escrito. */
    private String manejarVoz(String claveUsuario, JsonNode mensaje) {
        byte[] audio = telegram.descargarArchivo(mensaje.path("voice").path("file_id").asText());

        // El servicio de transcripción necesita un nombre de archivo con extensión;
        // las notas de voz de Telegram son .ogg
        ByteArrayResource recurso = new ByteArrayResource(audio) {
            @Override
            public String getFilename() {
                return "nota-de-voz.ogg";
            }
        };
        String textoTranscrito = modeloTranscripcion.transcribe(recurso);
        log.info("Nota de voz transcrita: {}", textoTranscrito);

        return asistente.conversar(claveUsuario, textoTranscrito, null, null);
    }

    /** Foto de factura -> el modelo "ve" la imagen (requiere un modelo con visión). */
    private String manejarFoto(String claveUsuario, JsonNode mensaje) {
        // Telegram envía la foto en varios tamaños; el último es el más grande
        JsonNode fotos = mensaje.path("photo");
        String idArchivo = fotos.get(fotos.size() - 1).path("file_id").asText();
        byte[] imagen = telegram.descargarArchivo(idArchivo);

        String pieDeFoto = mensaje.path("caption").asText("");
        String texto = "El usuario envió una foto de una factura o boleta. Lee los montos y registra los gastos. "
                + (pieDeFoto.isBlank() ? "" : "Nota del usuario: " + pieDeFoto);

        return asistente.conversar(claveUsuario, texto, imagen, "image/jpeg");
    }
}