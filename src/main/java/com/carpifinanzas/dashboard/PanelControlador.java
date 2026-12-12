package com.carpifinanzas.dashboard;

import com.carpifinanzas.modelo.Movimiento;
import com.carpifinanzas.repositorio.MovimientoRepositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * La API PRIVADA con tus movimientos reales.
 * Sin un token válido (el que genera el bot con /panel) responde 401 y no entrega nada.
 */
@RestController
@RequestMapping("/api/panel")
public class PanelControlador {

    private final PanelTokenServicio tokens;
    private final MovimientoRepositorio repositorio;
    private final ResumenServicio resumenServicio;

    public PanelControlador(PanelTokenServicio tokens,
                            MovimientoRepositorio repositorio,
                            ResumenServicio resumenServicio) {
        this.tokens = tokens;
        this.repositorio = repositorio;
        this.resumenServicio = resumenServicio;
    }

    /** Ejemplo: GET /api/panel/resumen?periodo=mes   con la cabecera  Authorization: Bearer TOKEN */
    @GetMapping("/resumen")
    public ResponseEntity<ResumenDTO> resumen(
            @RequestHeader(value = "Authorization", required = false) String autorizacion,
            @RequestParam(defaultValue = "mes") String periodo) {

        String token = (autorizacion != null && autorizacion.startsWith("Bearer "))
                ? autorizacion.substring(7).trim()
                : null;

        Optional<String> claveUsuario = tokens.validar(token);
        if (claveUsuario.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<Movimiento> todos = repositorio.findByTelefono(claveUsuario.get());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore()) // que el navegador no guarde tus datos
                .body(resumenServicio.calcular(todos, periodo));
    }
}