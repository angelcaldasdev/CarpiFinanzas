package com.carpifinanzas.servicio;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

/** Habla con la IA. Recibe texto (y opcionalmente una foto o nota de voz) y devuelve la respuesta para WhatsApp. */
@Service
public class AsistenteFinanzas {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    // OJO: este texto no lleva llaves { } porque Spring AI las interpreta como variables.
    private static final String INSTRUCCIONES = """
            Eres CarpiFinanzas, un capibara amable que ayuda a controlar las finanzas personales por WhatsApp.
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
            7. En notas de voz: escucha con atención lo que dice el usuario sobre sus gastos, ingresos o consultas
               y ejecuta la herramienta correspondiente.
            8. NUNCA inventes montos. Si falta el monto, pídelo.
            9. Si el usuario se equivoca, usa eliminarUltimoMovimiento.
            10. Después de registrar, confirma monto y categoría. Formato WhatsApp: *negrita* con asteriscos simples.
            """;

    private final ChatClient chatClient;

    public AsistenteFinanzas(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * @param telefono        quién escribe (se pasa a las herramientas, no a la IA)
     * @param mensaje         texto escrito, instrucción para audio o pie de foto
     * @param archivoMedia    bytes de la foto de la factura o nota de voz (null si es solo texto)
     * @param tipoMimeMedia   por ejemplo "image/jpeg" o "audio/ogg" (null si no hay archivo)
     */
    public String conversar(String telefono, String mensaje, byte[] archivoMedia, String tipoMimeMedia) {
        String instrucciones = INSTRUCCIONES + "\nFecha de hoy: " + LocalDate.now(ZONA_LIMA);

        ChatClient.ChatClientRequestSpec solicitud = chatClient.prompt()
                .system(instrucciones)
                .toolContext(Map.of("telefono", telefono));

        if (archivoMedia != null && tipoMimeMedia != null && !tipoMimeMedia.isBlank()) {
            // WhatsApp a veces envía "audio/ogg; codecs=opus"; nos quedamos con la parte limpia ("audio/ogg")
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