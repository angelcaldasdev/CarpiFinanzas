package com.carpifinanzas.herramientas;

import com.carpifinanzas.modelo.Movimiento;
import com.carpifinanzas.modelo.TipoMovimiento;
import com.carpifinanzas.repositorio.MovimientoRepositorio;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Las "manos" del chatbot. Spring AI le muestra estas funciones al modelo de IA;
 * cuando el usuario dice "compré pan por 2 soles", la IA decide llamar a registrarGasto
 * con los datos ya extraídos (monto, descripción y categoría).
 *
 * El identificador del usuario (en Telegram es "tg-" + su ID) llega en el ToolContext:
 * no lo decide la IA, así nadie puede ver los datos de otra persona.
 */
@Component
public class HerramientasFinanzas {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final LocalDate FECHA_MINIMA = LocalDate.of(2000, 1, 1);
    private static final LocalDate FECHA_MAXIMA = LocalDate.of(2100, 12, 31);

    private final MovimientoRepositorio repositorio;

    public HerramientasFinanzas(MovimientoRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    @Tool(description = "Registra un GASTO de dinero (algo que el usuario compró o pagó).")
    public String registrarGasto(
            @ToolParam(description = "Monto en soles, número positivo. Ej: 1.30") BigDecimal monto,
            @ToolParam(description = "Qué se compró, corto. Ej: shampoo") String descripcion,
            @ToolParam(description = "Categoría. Formato 'Principal' o 'Principal - Sub'. Ej: Alimentación - Desayuno") String categoria,
            @ToolParam(description = "Fecha del gasto en formato yyyy-MM-dd. Si es hoy, déjalo vacío", required = false) String fecha,
            ToolContext contexto) {

        if (monto == null || monto.signum() <= 0) {
            return "ERROR: el monto debe ser mayor que cero.";
        }
        String telefono = obtenerTelefono(contexto);
        LocalDate fechaGasto = convertirFecha(fecha, hoy());

        repositorio.save(new Movimiento(telefono, TipoMovimiento.GASTO, monto, descripcion, categoria, fechaGasto));
        return "Gasto guardado: " + soles(monto) + " en '" + categoria + "' (" + descripcion + ") el " + fechaGasto
                + ". Saldo actual: " + soles(calcularSaldo(telefono));
    }

    @Tool(description = "Registra un INGRESO de dinero: sueldo, plata recibida o el saldo inicial que el usuario tiene disponible.")
    public String registrarIngreso(
            @ToolParam(description = "Monto en soles, número positivo") BigDecimal monto,
            @ToolParam(description = "De dónde viene. Ej: sueldo, saldo inicial") String descripcion,
            @ToolParam(description = "Fecha en formato yyyy-MM-dd. Si es hoy, déjalo vacío", required = false) String fecha,
            ToolContext contexto) {

        if (monto == null || monto.signum() <= 0) {
            return "ERROR: el monto debe ser mayor que cero.";
        }
        String telefono = obtenerTelefono(contexto);
        LocalDate fechaIngreso = convertirFecha(fecha, hoy());

        repositorio.save(new Movimiento(telefono, TipoMovimiento.INGRESO, monto, descripcion, null, fechaIngreso));
        return "Ingreso guardado: " + soles(monto) + " (" + descripcion + "). Saldo actual: "
                + soles(calcularSaldo(telefono));
    }

    @Tool(description = "Dice cuánto dinero tiene disponible el usuario AHORA MISMO (todos los ingresos menos todos los gastos).")
    public String consultarSaldoActual(ToolContext contexto) {
        String telefono = obtenerTelefono(contexto);
        return "Saldo actual: " + soles(calcularSaldo(telefono));
    }

    @Tool(description = "Resumen de un periodo (semana, mes, día...): ingresos, gastos y gastos por categoría.")
    public String consultarResumenPeriodo(
            @ToolParam(description = "Fecha de inicio yyyy-MM-dd (incluida)") String fechaInicio,
            @ToolParam(description = "Fecha de fin yyyy-MM-dd (incluida)") String fechaFin,
            ToolContext contexto) {

        String telefono = obtenerTelefono(contexto);
        LocalDate desde = convertirFecha(fechaInicio, FECHA_MINIMA);
        LocalDate hasta = convertirFecha(fechaFin, hoy());

        BigDecimal ingresos = nuloACero(repositorio.sumarPorTipo(telefono, TipoMovimiento.INGRESO, desde, hasta));
        BigDecimal gastos = nuloACero(repositorio.sumarPorTipo(telefono, TipoMovimiento.GASTO, desde, hasta));

        StringBuilder resumen = new StringBuilder();
        resumen.append("Periodo ").append(desde).append(" a ").append(hasta).append(": ");
        resumen.append("ingresos ").append(soles(ingresos));
        resumen.append(", gastos ").append(soles(gastos));
        resumen.append(", balance del periodo ").append(soles(ingresos.subtract(gastos))).append(". ");
        resumen.append("Saldo actual total: ").append(soles(calcularSaldo(telefono))).append(". ");

        List<Object[]> filas = repositorio.sumarPorCategoria(telefono, TipoMovimiento.GASTO, desde, hasta);
        if (filas.isEmpty()) {
            resumen.append("No hay gastos en ese periodo.");
        } else {
            resumen.append("Gastos por categoría: ");
            for (Object[] fila : filas) {
                resumen.append(fila[0]).append(" = ").append(soles((BigDecimal) fila[1])).append("; ");
            }
        }
        return resumen.toString();
    }

    @Tool(description = "Lista los últimos movimientos (gastos e ingresos) registrados por el usuario, del más reciente al más antiguo.")
    public String listarUltimosMovimientos(
            @ToolParam(description = "Cuántos movimientos mostrar (por defecto 10, máximo 30)", required = false) Integer cantidad,
            ToolContext contexto) {

        String telefono = obtenerTelefono(contexto);
        int limite = (cantidad == null || cantidad < 1) ? 10 : Math.min(cantidad, 30);

        List<Movimiento> movimientos = repositorio.findByTelefonoOrderByCreadoEnDesc(telefono, PageRequest.of(0, limite));
        if (movimientos.isEmpty()) {
            return "Aún no hay movimientos registrados.";
        }

        StringBuilder lista = new StringBuilder();
        for (Movimiento movimiento : movimientos) {
            lista.append(movimiento.getFecha()).append(" | ")
                 .append(movimiento.getTipo()).append(" | ")
                 .append(soles(movimiento.getMonto())).append(" | ")
                 .append(movimiento.getDescripcion());
            if (movimiento.getCategoria() != null) {
                lista.append(" | ").append(movimiento.getCategoria());
            }
            lista.append("\n");
        }
        lista.append("Saldo actual: ").append(soles(calcularSaldo(telefono)));
        return lista.toString();
    }

    @Tool(description = "Lista las categorías de gasto que el usuario ya ha usado. Llámala ANTES de registrar un gasto para reutilizar una categoría existente.")
    public String listarCategorias(ToolContext contexto) {
        List<String> categorias = repositorio.listarCategorias(obtenerTelefono(contexto));
        return categorias.isEmpty() ? "Aún no hay categorías." : String.join(" | ", categorias);
    }

    @Tool(description = "Elimina el ÚLTIMO movimiento registrado. Úsalo solo si el usuario dice que se equivocó.")
    public String eliminarUltimoMovimiento(ToolContext contexto) {
        String telefono = obtenerTelefono(contexto);
        Optional<Movimiento> ultimo = repositorio.findFirstByTelefonoOrderByCreadoEnDesc(telefono);
        if (ultimo.isEmpty()) {
            return "No hay movimientos para eliminar.";
        }
        Movimiento movimiento = ultimo.get();
        repositorio.delete(movimiento);
        return "Eliminado: " + movimiento.getTipo() + " de " + soles(movimiento.getMonto())
                + " (" + movimiento.getDescripcion() + "). Saldo actual: " + soles(calcularSaldo(telefono));
    }

    // ------------------------- métodos de apoyo -------------------------

    private String obtenerTelefono(ToolContext contexto) {
        return (String) contexto.getContext().get("telefono");
    }

    private LocalDate hoy() {
        return LocalDate.now(ZONA_LIMA);
    }

    /** Todos los ingresos menos todos los gastos de esa persona. */
    private BigDecimal calcularSaldo(String telefono) {
        BigDecimal ingresos = nuloACero(repositorio.sumarPorTipo(telefono, TipoMovimiento.INGRESO, FECHA_MINIMA, FECHA_MAXIMA));
        BigDecimal gastos = nuloACero(repositorio.sumarPorTipo(telefono, TipoMovimiento.GASTO, FECHA_MINIMA, FECHA_MAXIMA));
        return ingresos.subtract(gastos);
    }

    private BigDecimal nuloACero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    /** Convierte "2026-12-09" en fecha; si viene vacío o mal escrito, usa la fecha por defecto. */
    private LocalDate convertirFecha(String texto, LocalDate porDefecto) {
        if (texto == null || texto.isBlank()) {
            return porDefecto;
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            return porDefecto;
        }
    }

    private String soles(BigDecimal monto) {
        return String.format(Locale.US, "S/ %.2f", monto);
    }
}