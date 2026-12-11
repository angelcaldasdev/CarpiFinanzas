package com.carpifinanzas.dashboard;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * La API que consultará el dashboard.
 * Por ahora solo el modo DEMO (datos ficticios, público). El modo real vendrá después.
 */
@RestController
@RequestMapping("/api")
public class DashboardControlador {

    private final ResumenServicio resumenServicio;

    public DashboardControlador(ResumenServicio resumenServicio) {
        this.resumenServicio = resumenServicio;
    }

    /** Ejemplo: /api/demo/resumen?periodo=mes   (periodo: semana, mes o todo) */
    @GetMapping("/demo/resumen")
    public ResumenDTO resumenDemo(@RequestParam(defaultValue = "mes") String periodo) {
        return resumenServicio.calcular(DatosDemo.generar(), periodo);
    }
}