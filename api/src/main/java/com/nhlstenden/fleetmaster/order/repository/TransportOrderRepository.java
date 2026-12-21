package com.nhlstenden.fleetmaster.order.repository;

import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.Optional;

// No delete(): orders are cancelled, never removed (no DELETE right, V302)
public interface TransportOrderRepository extends Repository<TransportOrder, Integer>
{
    TransportOrder save(TransportOrder order);

    // ---- Planner: always scoped by company ----
    // EntityGraph loads the linked rows in the same query, so a list of 20 orders is 1 query, not 100
    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Page<TransportOrder> findAllByCompanyId(Integer companyId, Pageable pageable);

    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Page<TransportOrder> findAllByCompanyIdAndStatus(Integer companyId, OrderStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Optional<TransportOrder> findByIdAndCompanyId(Integer id, Integer companyId);

    // Licence limit "active orders" (LicenceService.checkCanAdd)
    long countByCompanyIdAndStatusIn(Integer companyId, Collection<OrderStatus> statuses);

    // ---- Driver: only his own orders ----
    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Page<TransportOrder> findAllByDriver_IdAndStatusIn(Integer driverId, Collection<OrderStatus> statuses,
                                                       Pageable pageable);
    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Optional<TransportOrder> findByIdAndDriver_Id(Integer id, Integer driverId);

    // ---- Warehouse: orders loaded at his own location ----
    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Optional<TransportOrder> findByIdAndCompanyIdAndWarehouseLocationId(Integer id, Integer companyId, Integer locationId);
    @EntityGraph(attributePaths = {"pickupAddress", "deliveryAddress", "loadType", "vehicle", "driver"})
    Page<TransportOrder> findAllByCompanyIdAndWarehouseLocationIdAndStatusIn(
            Integer companyId, Integer locationId, Collection<OrderStatus> statuses, Pageable pageable);
}
