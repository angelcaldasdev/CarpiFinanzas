package com.carpifinanzas.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * El "buzón" que Meta visita:
 *  - GET  /webhook -> solo una vez, para comprobar que este servidor es tuyo.
 *  - POST /webhook -> cada vez que alguien te escribe por WhatsApp.
 */
@RestController
@RequestMapping("/webhook")
public class WhatsAppControlador {

    private final ProcesadorMensajes procesador;
    private final String tokenVerificacion;

    public WhatsAppControlador(ProcesadorMensajes procesador,
                               @Value("${whatsapp.verify-token}") String tokenVerificacion) {
        this.procesador = procesador;
        this.tokenVerificacion = tokenVerificacion;
    }

    @GetMapping
    public ResponseEntity<String> verificar(@RequestParam("hub.mode") String modo,
                                            @RequestParam("hub.verify_token") String token,
                                            @RequestParam("hub.challenge") String desafio) {
        if ("subscribe".equals(modo) && tokenVerificacion.equals(token)) {
            return ResponseEntity.ok(desafio); // Meta espera que le devolvamos el "desafío"
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @PostMapping
    public ResponseEntity<Void> recibir(@RequestBody JsonNode cuerpo) {
        procesador.procesarAsincrono(cuerpo);
        return ResponseEntity.ok().build(); // responder rápido para que Meta no reintente
    }
}
