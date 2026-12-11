package com.carpifinanzas.dashboard;

import com.carpifinanzas.modelo.Movimiento;
import com.carpifinanzas.modelo.TipoMovimiento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Datos FICTICIOS para el dashboard de demostración.
 * Nunca se guardan en la base de datos: se generan en memoria cada vez.
 * Usan una "semilla" fija, así los montos son siempre los mismos y solo cambian las fechas.
 */
public final class DatosDemo {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final String USUARIO_DEMO = "demo";
    private static final int DIAS_DE_HISTORIA = 45;

    /** Un tipo de gasto que se repite, con su rango de monto y qué tan seguido ocurre. */
    private record Plantilla(String descripcion, String categoria, double minimo, double maximo, double probabilidad) {
    }

    private static final List<Plantilla> PLANTILLAS = List.of(
            new Plantilla("Pan para el desayuno", "Alimentación - Desayuno", 2, 6, 0.80),
            new Plantilla("Almuerzo (menú)", "Alimentación - Almuerzo", 10, 18, 0.70),
            new Plantilla("Pasaje", "Transporte", 3, 8, 0.60),
            new Plantilla("Agua", "Alimentación - Bebida", 2, 4, 0.50),
            new Plantilla("Snack", "Alimentación - Snack", 2, 6, 0.40),
            new Plantilla("Cancha de fútbol", "Entretenimiento - Deporte", 8, 12, 0.10),
            new Plantilla("Shampoo", "Limpieza personal", 6, 20, 0.04),
            new Plantilla("Streaming", "Suscripciones", 20, 40, 0.03));

    private DatosDemo() {
        // Clase de utilidad: no se crean objetos de ella
    }

    public static List<Movimiento> generar() {
        LocalDate hoy = LocalDate.now(ZONA_LIMA);
        Random azar = new Random(42); // semilla fija = datos repetibles
        List<Movimiento> movimientos = new ArrayList<>();

        // Ingresos
        movimientos.add(ingreso("1200.00", "Saldo inicial", hoy.minusDays(DIAS_DE_HISTORIA)));
        movimientos.add(ingreso("1800.00", "Sueldo", hoy.minusDays(30)));
        movimientos.add(ingreso("400.00", "Trabajo freelance", hoy.minusDays(10)));

        // Gastos fijos del mes
        movimientos.add(gasto("75.00", "Internet", "Servicios - Internet", hoy.minusDays(25)));
        movimientos.add(gasto("120.00", "Recibo de luz y agua", "Servicios - Luz y agua", hoy.minusDays(14)));

        // Gastos del día a día: cada día cada plantilla "ocurre" según su probabilidad
        for (int dias = DIAS_DE_HISTORIA - 1; dias >= 0; dias--) {
            LocalDate fecha = hoy.minusDays(dias);
            for (Plantilla plantilla : PLANTILLAS) {
                if (azar.nextDouble() < plantilla.probabilidad()) {
                    double monto = plantilla.minimo() + azar.nextDouble() * (plantilla.maximo() - plantilla.minimo());
                    movimientos.add(new Movimiento(USUARIO_DEMO, TipoMovimiento.GASTO,
                            BigDecimal.valueOf(monto).setScale(2, RoundingMode.HALF_UP),
                            plantilla.descripcion(), plantilla.categoria(), fecha));
                }
            }
        }
        return movimientos;
    }

    private static Movimiento ingreso(String monto, String descripcion, LocalDate fecha) {
        return new Movimiento(USUARIO_DEMO, TipoMovimiento.INGRESO, new BigDecimal(monto), descripcion, null, fecha);
    }

    private static Movimiento gasto(String monto, String descripcion, String categoria, LocalDate fecha) {
        return new Movimiento(USUARIO_DEMO, TipoMovimiento.GASTO, new BigDecimal(monto), descripcion, categoria, fecha);
    }
}