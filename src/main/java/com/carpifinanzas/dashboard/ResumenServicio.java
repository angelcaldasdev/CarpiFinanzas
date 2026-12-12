package com.carpifinanzas.dashboard;

import com.carpifinanzas.modelo.Movimiento;
import com.carpifinanzas.modelo.TipoMovimiento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Convierte una lista de movimientos en el resumen que muestra el dashboard.
 * No sabe de dónde vienen los datos (base real o demo): solo calcula.
 */
@Service
public class ResumenServicio {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    /** Un "gasto hormiga" es un gasto pequeño y frecuente: hasta este monto. */
    private static final BigDecimal LIMITE_GASTO_HORMIGA = new BigDecimal("10.00");

    /**
     * @param todos   todos los movimientos de la persona
     * @param periodo "semana" (últimos 7 días), "mes" (últimos 30 días) o "todo"
     */
    public ResumenDTO calcular(List<Movimiento> todos, String periodo) {
        LocalDate hoy = LocalDate.now(ZONA_LIMA);
        LocalDate desde = switch (periodo) {
            case "semana" -> hoy.minusDays(6);
            case "mes" -> hoy.minusDays(29);
            default -> LocalDate.of(2000, 1, 1);
        };

        // Solo los movimientos que caen dentro del periodo elegido
        List<Movimiento> delPeriodo = todos.stream()
                .filter(m -> !m.getFecha().isBefore(desde) && !m.getFecha().isAfter(hoy))
                .toList();
        List<Movimiento> gastosDelPeriodo = delPeriodo.stream()
                .filter(m -> m.getTipo() == TipoMovimiento.GASTO)
                .toList();

        // El saldo siempre cuenta TODA la historia, no solo el periodo
        BigDecimal saldoActual = sumar(todos, TipoMovimiento.INGRESO).subtract(sumar(todos, TipoMovimiento.GASTO));
        BigDecimal ingresos = sumar(delPeriodo, TipoMovimiento.INGRESO);
        BigDecimal gastos = sumar(delPeriodo, TipoMovimiento.GASTO);

        // Gastos hormiga: los pequeños, que suman mucho sin sentirlo
        List<Movimiento> hormigas = gastosDelPeriodo.stream()
                .filter(m -> m.getMonto().compareTo(LIMITE_GASTO_HORMIGA) <= 0)
                .toList();
        BigDecimal totalHormigas = hormigas.stream()
                .map(Movimiento::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Gastos por categoría, de mayor a menor
        Map<String, BigDecimal> porCategoria = gastosDelPeriodo.stream().collect(Collectors.groupingBy(
                m -> m.getCategoria() == null ? "Sin categoría" : m.getCategoria(),
                Collectors.reducing(BigDecimal.ZERO, Movimiento::getMonto, BigDecimal::add)));
        List<ResumenDTO.CategoriaTotal> categorias = porCategoria.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(e -> new ResumenDTO.CategoriaTotal(e.getKey(), e.getValue()))
                .toList();

        // Gastos por día, en orden cronológico (TreeMap ordena por fecha)
        Map<LocalDate, BigDecimal> porDia = gastosDelPeriodo.stream().collect(Collectors.groupingBy(
                Movimiento::getFecha,
                TreeMap::new,
                Collectors.reducing(BigDecimal.ZERO, Movimiento::getMonto, BigDecimal::add)));
        List<ResumenDTO.DiaTotal> dias = porDia.entrySet().stream()
                .map(e -> new ResumenDTO.DiaTotal(e.getKey(), e.getValue()))
                .toList();

        // Los 200 movimientos más recientes del periodo (el panel muestra 8 y, al filtrar, todos los que coincidan)
        List<ResumenDTO.MovimientoDTO> ultimos = delPeriodo.stream()
                .sorted(Comparator.comparing(Movimiento::getFecha)
                        .thenComparing(Movimiento::getCreadoEn)
                        .reversed())
                .limit(200)
                .map(m -> new ResumenDTO.MovimientoDTO(
                        m.getFecha(), m.getTipo().name(), m.getMonto(), m.getDescripcion(), m.getCategoria()))
                .toList();

        return new ResumenDTO(periodo, desde, hoy, saldoActual, ingresos, gastos,
                totalHormigas, hormigas.size(), categorias, dias, ultimos);
    }

    /** Suma los montos de un tipo (INGRESO o GASTO). */
    private BigDecimal sumar(List<Movimiento> movimientos, TipoMovimiento tipo) {
        return movimientos.stream()
                .filter(m -> m.getTipo() == tipo)
                .map(Movimiento::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}