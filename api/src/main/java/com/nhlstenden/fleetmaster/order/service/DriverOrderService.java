package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.dto.RouteStopRequest;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import org.springframework.data.domain.Pageable;

/**
 * Orders seen by the driver. The driverId always comes from the JWT (claim user_id),
 * so a driver only sees and records the route of orders assigned to him.
 */
public interface DriverOrderService
{
    /** Own orders; without a status: the ones still to drive (ASSIGNED and IN_TRANSIT). */
    PageResponse<OrderResponse> list(Integer driverId, OrderStatus status, Pageable pageable);

    /** One own order with its route. 404 if it is not assigned to this driver. */
    OrderResponse get(Integer driverId, Integer orderId);

    /**
     * Records a departure, stopover or arrival. The trigger (V301) then moves the order on:
     * DEPARTURE → IN_TRANSIT, ARRIVAL → COMPLETED. Returns the order as it is after that.
     */
    OrderResponse recordStop(Integer driverId, Integer orderId, RouteStopRequest request);
}