package com.carpifinanzas.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Un movimiento de dinero (ingreso o gasto).
 * Guarda el teléfono de quien lo registró: así, cuando otras personas usen
 * CarpiFinanzas, cada una verá solo sus propios datos.
 */
@Entity
@Table(name = "movimientos")
public class Movimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Número de WhatsApp del dueño del movimiento (ej. 51999999999). */
    @Column(nullable = false)
    private String telefono;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimiento tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    private String descripcion;

    /** Ej: "Limpieza personal" o "Alimentación - Desayuno". Solo se usa en gastos. */
    private String categoria;

    /** Fecha en la que ocurrió el movimiento. */
    @Column(nullable = false)
    private LocalDate fecha;

    /** Momento exacto en que se guardó el registro. */
    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    // Constructor vacío que exige JPA
    public Movimiento() {
    }

    public Movimiento(String telefono, TipoMovimiento tipo, BigDecimal monto,
                      String descripcion, String categoria, LocalDate fecha) {
        this.telefono = telefono;
        this.tipo = tipo;
        this.monto = monto;
        this.descripcion = descripcion;
        this.categoria = categoria;
        this.fecha = fecha;
    }

    public Long getId() { return id; }
    public String getTelefono() { return telefono; }
    public TipoMovimiento getTipo() { return tipo; }
    public BigDecimal getMonto() { return monto; }
    public String getDescripcion() { return descripcion; }
    public String getCategoria() { return categoria; }
    public LocalDate getFecha() { return fecha; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
