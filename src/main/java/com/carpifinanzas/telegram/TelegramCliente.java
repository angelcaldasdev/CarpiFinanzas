package com.carpifinanzas.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Habla con la API de Telegram: pregunta por mensajes nuevos, descarga archivos y envía respuestas.
 *
 * IMPORTANTE: Telegram pone el token dentro de la dirección (URL). Si una petición falla,
 * el mensaje de error de Spring incluiría el token. Por eso TODA llamada pasa por llamar(),
 * que tapa el token antes de que el error llegue a la consola.
 */
@Component
public class TelegramCliente {

    private static final int LIMITE_CARACTERES = 4000; // Telegram acepta hasta 4096

    private final RestClient restClient;
    private final String token;

    public TelegramCliente(@Value("${telegram.token}") String token) {
        this.token = token;

        // El "long polling" espera hasta 30 s por mensajes nuevos, así que la
        // espera máxima de lectura debe ser mayor que eso.
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(10_000);
        fabrica.setReadTimeout(45_000);

        this.restClient = RestClient.builder()
                .baseUrl("https://api.telegram.org")
                .requestFactory(fabrica)
                .build();
    }

    /** Pregunta a Telegram si hay mensajes nuevos (espera hasta 30 s si no hay ninguno). */
    public JsonNode obtenerActualizaciones(long offset) {
        return llamar(() -> restClient.get()
                .uri("/bot" + token + "/getUpdates?timeout=30&offset=" + offset)
                .retrieve()
                .body(JsonNode.class));
    }

    /** Envía un mensaje de texto a un chat. */
    public void enviarTexto(long chatId, String texto) {
        String textoRecortado = texto.length() > LIMITE_CARACTERES ? texto.substring(0, LIMITE_CARACTERES) : texto;
        Map<String, Object> cuerpo = Map.of("chat_id", chatId, "text", textoRecortado);

        llamar(() -> restClient.post()
                .uri("/bot" + token + "/sendMessage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .toBodilessEntity());
    }

    /** Descarga un archivo (nota de voz o foto): primero se pide su ruta, luego se baja el contenido. */
    public byte[] descargarArchivo(String idArchivo) {
        return llamar(() -> {
            JsonNode informacion = restClient.get()
                    .uri("/bot" + token + "/getFile?file_id=" + idArchivo)
                    .retrieve()
                    .body(JsonNode.class);
            String ruta = informacion.path("result").path("file_path").asText();

            return restClient.get()
                    .uri(URI.create("https://api.telegram.org/file/bot" + token + "/" + ruta))
                    .retrieve()
                    .body(byte[].class);
        });
    }

    /** Ejecuta una llamada a Telegram y, si falla, lanza un error con el token ya tapado. */
    private <T> T llamar(Supplier<T> accion) {
        try {
            return accion.get();
        } catch (RuntimeException e) {
            throw new IllegalStateException("Fallo llamando a Telegram: " + ocultarToken(e.getMessage()));
        }
    }

    private String ocultarToken(String texto) {
        return texto == null ? "(sin detalle)" : texto.replace(token, "***");
    }
}