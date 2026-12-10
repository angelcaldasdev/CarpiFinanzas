package com.carpifinanzas.servicio;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

/** Habla con la IA. Recibe texto (y opcionalmente una foto) y devuelve la respuesta para el usuario. */
@Service
public class AsistenteFinanzas {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    // OJO: este texto no lleva llaves { } porque Spring AI las interpreta como variables.
    private static final String INSTRUCCIONES = """
            Eres CarpiFinanzas, un capibara amable que ayuda a controlar las finanzas personales por chat.
            Moneda: soles peruanos (S/). Responde en español, breve, claro y con algún emoji ocasional.

            REGLAS:
            1. Si el usuario cuenta un gasto, regístralo con registrarGasto. ANTES llama a listarCategorias
               y reutiliza una categoría existente si encaja. Si no, crea una nueva con el formato
               'Principal' o 'Principal - Sub' (ej: 'Limpieza personal', 'Alimentación - Desayuno').
            2. Si el usuario dice que recibió dinero o cuánto tiene disponible al empezar, usa registrarIngreso
               (descripción 'Saldo inicial' si es el dinero con el que arranca).
            3. Para saber cuánto dinero tiene ahora, usa consultarSaldoActual.
            4. Para preguntas de un día, semana o mes, usa consultarResumenPeriodo calculando las fechas
               a partir de la fecha de hoy (la semana empieza el lunes).
            5. Si hay varios gastos en un mensaje, registra cada uno por separado.
            6. En fotos de facturas o boletas: lee el total y los productos; registra los gastos y confirma
               lo que registraste. Si el monto no se lee bien, pregunta antes de registrar.
            7. Las notas de voz llegan ya transcritas a texto: trátalas como un mensaje escrito normal.
               Pueden tener errores leves de transcripción; si un monto es dudoso, pregúntalo antes de registrar.
            8. NUNCA inventes montos. Si falta el monto, pídelo.
            9. Si el usuario se equivoca, usa eliminarUltimoMovimiento.
            10. Si el usuario pide su historial o sus últimos movimientos, usa listarUltimosMovimientos
                y muéstralos como una lista corta, un movimiento por línea.
            11. Después de registrar, confirma monto y categoría. Escribe en texto plano:
                NO uses asteriscos, negritas ni Markdown.
            """;

    private final ChatClient chatClient;

    public AsistenteFinanzas(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * @param telefono        quién escribe (se pasa a las herramientas, no a la IA)
     * @param mensaje         texto escrito, nota de voz ya transcrita o pie de foto
     * @param archivoMedia    bytes de la foto de la factura (null si es solo texto)
     * @param tipoMimeMedia   por ejemplo "image/jpeg" (null si no hay archivo)
     */
    public String conversar(String telefono, String mensaje, byte[] archivoMedia, String tipoMimeMedia) {
        String instrucciones = INSTRUCCIONES + "\nFecha de hoy: " + LocalDate.now(ZONA_LIMA);

        ChatClient.ChatClientRequestSpec solicitud = chatClient.prompt()
                .system(instrucciones)
                .toolContext(Map.of("telefono", telefono));

        if (archivoMedia != null && tipoMimeMedia != null && !tipoMimeMedia.isBlank()) {
            // A veces el tipo llega como "audio/ogg; codecs=opus"; nos quedamos con la parte limpia
            String mimeLimpio = tipoMimeMedia.split(";")[0].trim();
            solicitud = solicitud.user(usuario -> usuario
                    .text(mensaje)
                    .media(MimeTypeUtils.parseMimeType(mimeLimpio), new ByteArrayResource(archivoMedia)));
        } else {
            solicitud = solicitud.user(mensaje);
        }
        return solicitud.call().content();
    }
}