package com.carpifinanzas.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint mínimo para que Render y el "ping" externo sepan que la app está viva.
 * A propósito NO consulta la base de datos, para no mantener despierta la de Neon.
 */
@RestController
public class PingControlador {

    @GetMapping("/ping")
    public String ping() {
        return "ok";
    }
}
