package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.order.dto.AssignmentRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import org.springframework.data.domain.Pageable;

/**
 * Transport orders for the planner. The companyId always comes from the JWT,
 * so a company only ever sees and changes its own orders.
 */
public interface OrderService
{
    PageResponse<OrderResponse> list(Integer companyId, OrderStatus status, Pageable pageable);

    /** One order with its recorded route. 404 if it is not this company's order. */
    OrderResponse get(Integer companyId, Integer orderId);

    /** New order (PLANNED). 409 when the licence allows no more active orders. */
    OrderResponse create(Integer companyId, OrderRequest request);

    /** Change the details while the order is PLANNED or ASSIGNED. */
    OrderResponse update(Integer companyId, Integer orderId, OrderRequest request);

    /** Choose vehicle and driver: the order becomes ASSIGNED. */
    OrderResponse assign(Integer companyId, Integer orderId, AssignmentRequest request);

    /** Cancel while PLANNED or ASSIGNED; the order is kept as history. */
    OrderResponse cancel(Integer companyId, Integer orderId);
}