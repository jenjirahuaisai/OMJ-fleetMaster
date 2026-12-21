package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import org.springframework.data.domain.Pageable;

/**
 * Orders seen by a warehouse employee: only those loaded at his own warehouse
 * (user_account.location_id). Company and user always come from the JWT.
 */
public interface WarehouseOrderService
{
    /** Orders at my warehouse; without a status: the ones still to load (PLANNED and ASSIGNED). */
    PageResponse<OrderResponse> list(Integer companyId, Integer userId, OrderStatus status, Pageable pageable);

    /** One order at my warehouse, with its route. 404 if it is loaded elsewhere. */
    OrderResponse get(Integer companyId, Integer userId, Integer orderId);

    /** Registers that the goods are loaded (only once, only while ASSIGNED). */
    OrderResponse registerLoading(Integer companyId, Integer userId, Integer orderId);
}