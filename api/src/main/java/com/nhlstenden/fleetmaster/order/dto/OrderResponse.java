package com.nhlstenden.fleetmaster.order.dto;

import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.RouteStop;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;

import java.time.LocalDateTime;
import java.util.List;

// What the API returns about an order. Vehicle and driver as a short summary, never the whole object.
public record OrderResponse(
        Integer id,
        String customerName,
        AddressResponse pickupAddress,
        AddressResponse deliveryAddress,
        String loadType,
        int weightKg,
        LocalDateTime plannedPickupAt,
        LocalDateTime plannedDeliveryAt,
        OrderStatus status,
        VehicleSummary vehicle,
        DriverSummary driver,
        Integer warehouseLocationId,
        LocalDateTime loadedAt,
        LocalDateTime createdAt,
        LocalDateTime completedAt,
        List<RouteStopResponse> route)
{
    public record VehicleSummary(Integer id, String licencePlate)
    {
    }

    public record DriverSummary(Integer id, String fullName)
    {
    }

    /** For lists: without the route (keeps the list small and fast). */
    public static OrderResponse from(TransportOrder order)
    {
        return from(order, List.of());
    }

    /** For one order: with its recorded route. */
    public static OrderResponse from(TransportOrder order, List<RouteStop> stops)
    {
        VehicleSummary vehicle = (order.getVehicle() == null) ? null
                : new VehicleSummary(order.getVehicle().getId(), order.getVehicle().getLicencePlate());
        DriverSummary driver = (order.getDriver() == null) ? null
                : new DriverSummary(order.getDriver().getId(), order.getDriver().getFullName());

        return new OrderResponse(
                order.getId(),
                order.getCustomerName(),
                AddressResponse.from(order.getPickupAddress()),
                AddressResponse.from(order.getDeliveryAddress()),
                order.getLoadType().getCode(),
                order.getWeightKg(),
                order.getPlannedPickupAt(),
                order.getPlannedDeliveryAt(),
                order.getStatus(),
                vehicle,
                driver,
                order.getWarehouseLocationId(),
                order.getLoadedAt(),
                order.getCreatedAt(),
                order.getCompletedAt(),
                stops.stream().map(RouteStopResponse::from).toList());
    }
}