package com.carpifinanzas.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Habla con la WhatsApp Cloud API de Meta: descarga audios/fotos y envía respuestas. */
@Component
public class WhatsAppCliente {

    private static final int LIMITE_CARACTERES = 4000; // WhatsApp acepta hasta 4096

    private final RestClient restClient;
    private final String idNumeroTelefono;

    public WhatsAppCliente(@Value("${whatsapp.token}") String token,
                           @Value("${whatsapp.phone-number-id}") String idNumeroTelefono,
                           @Value("${whatsapp.version}") String version) {
        this.idNumeroTelefono = idNumeroTelefono;
        this.restClient = RestClient.builder()
                .baseUrl("https://graph.facebook.com/" + version)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
    }

    /** Descarga un audio o imagen: primero se pide la URL temporal, luego se baja el archivo. */
    public ArchivoMedia descargarMedia(String idMedia) {
        JsonNode informacion = restClient.get()
                .uri("/{id}", idMedia)
                .retrieve()
                .body(JsonNode.class);

        String url = informacion.path("url").asText();
        String tipoMime = informacion.path("mime_type").asText();

        byte[] contenido = restClient.get()
                .uri(URI.create(url)) // la descarga también exige el token (ya va en la cabecera)
                .retrieve()
                .body(byte[].class);

        return new ArchivoMedia(contenido, tipoMime);
    }

    /** Envía un mensaje de texto a un número de WhatsApp. */
    public void enviarTexto(String destino, String texto) {
        String textoRecortado = texto.length() > LIMITE_CARACTERES ? texto.substring(0, LIMITE_CARACTERES) : texto;

        Map<String, Object> cuerpo = Map.of(
                "messaging_product", "whatsapp",
                "to", destino,
                "type", "text",
                "text", Map.of("body", textoRecortado));

        restClient.post()
                .uri("/{id}/messages", idNumeroTelefono)
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .toBodilessEntity();
    }
}
