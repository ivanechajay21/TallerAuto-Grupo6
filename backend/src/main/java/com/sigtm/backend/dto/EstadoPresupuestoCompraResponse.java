package com.sigtm.backend.dto;

import java.math.BigDecimal;

/**
 * Estado de consumo del presupuesto mensual de compras.
 *
 * @param period            período en formato {@code AAAA-MM}
 * @param limitAmount       límite configurado
 * @param committedAmount   importe comprometido por órdenes vigentes del período
 * @param availableAmount   saldo disponible; {@code 0} cuando el presupuesto está inactivo
 * @param percentageUsed    porcentaje consumido; {@code 0} cuando el presupuesto está inactivo
 * @param alertPercentage   umbral de alerta configurado
 * @param status            {@code DISPONIBLE}, {@code ALERTA}, {@code EXCEDIDO} o {@code INACTIVO}
 * @param active            indica si el presupuesto se encuentra activo
 */
public record EstadoPresupuestoCompraResponse(String period, BigDecimal limitAmount, BigDecimal committedAmount,
                                              BigDecimal availableAmount, BigDecimal percentageUsed, Integer alertPercentage,
                                              String status, Boolean active) {
}
