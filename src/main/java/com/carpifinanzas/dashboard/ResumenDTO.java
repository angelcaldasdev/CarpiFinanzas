package com.carpifinanzas.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Lo que la API le entrega al dashboard (se convierte automáticamente a JSON).
 * Un "record" es una clase compacta de solo datos: Java crea sola los getters.
 */
public record ResumenDTO(
        String periodo,
        LocalDate desde,
        LocalDate hasta,
        BigDecimal saldoActual,
        BigDecimal ingresosPeriodo,
        BigDecimal gastosPeriodo,
        BigDecimal gastosHormiga,
        int cantidadGastosHormiga,
        List<CategoriaTotal> gastosPorCategoria,
        List<DiaTotal> gastosPorDia,
        List<MovimientoDTO> ultimosMovimientos) {

    /** Total gastado en una categoría (para el gráfico de dona). */
    public record CategoriaTotal(String categoria, BigDecimal total) {
    }

    /** Total gastado en un día (para el gráfico de barras). */
    public record DiaTotal(LocalDate fecha, BigDecimal total) {
    }

    /** Un movimiento para la lista de "últimos movimientos". */
    public record MovimientoDTO(LocalDate fecha, String tipo, BigDecimal monto, String descripcion, String categoria) {
    }
}