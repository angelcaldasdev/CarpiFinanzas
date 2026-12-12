package com.carpifinanzas.repositorio;

import com.carpifinanzas.modelo.Movimiento;
import com.carpifinanzas.modelo.TipoMovimiento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

public interface MovimientoRepositorio extends JpaRepository<Movimiento, Long> {
    
    /** Todos los movimientos de una persona (para armar el panel). */
    List<Movimiento> findByTelefono(String telefono);
    
    /** Borra todos los movimientos de una persona. Devuelve cuántos borró. */
    @Modifying
    @Transactional
    @Query("DELETE FROM Movimiento m WHERE m.telefono = :telefono")
    int borrarTodo(@Param("telefono") String telefono);
    

    /** Suma los montos de un tipo (INGRESO o GASTO) de una persona en un rango de fechas. Puede devolver null. */
    @Query("SELECT SUM(m.monto) FROM Movimiento m "
            + "WHERE m.telefono = :telefono AND m.tipo = :tipo AND m.fecha BETWEEN :desde AND :hasta")
    BigDecimal sumarPorTipo(@Param("telefono") String telefono,
                            @Param("tipo") TipoMovimiento tipo,
                            @Param("desde") LocalDate desde,
                            @Param("hasta") LocalDate hasta);

    /** Total gastado por categoría (de mayor a menor). Cada fila es: [categoria, total]. */
    @Query("SELECT m.categoria, SUM(m.monto) FROM Movimiento m "
            + "WHERE m.telefono = :telefono AND m.tipo = :tipo AND m.fecha BETWEEN :desde AND :hasta "
            + "GROUP BY m.categoria ORDER BY SUM(m.monto) DESC")
    List<Object[]> sumarPorCategoria(@Param("telefono") String telefono,
                                     @Param("tipo") TipoMovimiento tipo,
                                     @Param("desde") LocalDate desde,
                                     @Param("hasta") LocalDate hasta);

    /** Categorías que esta persona ya ha usado (para reutilizarlas y no duplicarlas). */
    @Query("SELECT DISTINCT m.categoria FROM Movimiento m "
            + "WHERE m.telefono = :telefono AND m.categoria IS NOT NULL")
    List<String> listarCategorias(@Param("telefono") String telefono);

    /** Último movimiento registrado (sirve para deshacer un error). */
    Optional<Movimiento> findFirstByTelefonoOrderByCreadoEnDesc(String telefono);

    /**
     * Últimos movimientos de una persona, del más reciente al más antiguo.
     * El parámetro Pageable limita cuántos se traen (ej. PageRequest.of(0, 10) = los 10 últimos).
     */
    List<Movimiento> findByTelefonoOrderByCreadoEnDesc(String telefono, Pageable paginacion);
}