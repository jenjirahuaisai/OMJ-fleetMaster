package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.common.repository.AddressRepository;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.dto.RouteStopRequest;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.RouteStop;
import com.nhlstenden.fleetmaster.order.entity.StopType;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;
import com.nhlstenden.fleetmaster.order.repository.RouteStopRepository;
import com.nhlstenden.fleetmaster.order.repository.TransportOrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Service
public class DriverOrderServiceImpl implements DriverOrderService
{
    /** What a driver sees by default: orders still to drive. */
    static final Set<OrderStatus> TO_DRIVE = EnumSet.of(OrderStatus.ASSIGNED, OrderStatus.IN_TRANSIT);

    // MySQL SQLSTATE of our own SIGNAL in the trigger (a route rule was broken)
    private static final String RULE_BROKEN = "45000";

    private final TransportOrderRepository orders;
    private final RouteStopRepository stops;
    private final AddressRepository addresses;
    private final EntityManager entityManager;

    public DriverOrderServiceImpl(TransportOrderRepository orders, RouteStopRepository stops,
                                  AddressRepository addresses, EntityManager entityManager)
    {
        this.orders = orders;
        this.stops = stops;
        this.addresses = addresses;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(Integer driverId, OrderStatus status, Pageable pageable)
    {
        Set<OrderStatus> statuses = (status == null) ? TO_DRIVE : EnumSet.of(status);
        return PageResponse.from(this.orders.findAllByDriver_IdAndStatusIn(driverId, statuses, pageable)
                .map(OrderResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse get(Integer driverId, Integer orderId)
    {
        TransportOrder order = findOwnOrder(driverId, orderId);
        return OrderResponse.from(order, this.stops.findAllByOrder_IdOrderByRecordedAtAsc(orderId));
    }

    @Override
    @Transactional
    public OrderResponse recordStop(Integer driverId, Integer orderId, RouteStopRequest request)
    {
        TransportOrder order = findOwnOrder(driverId, orderId);
        checkRouteOrder(order.getStatus(), request.type());

        Address address = (request.address() != null)
                ? this.addresses.save(request.address().toEntity())
                : defaultAddress(order, request.type());
        String note = (request.note() == null || request.note().isBlank()) ? null : request.note().trim();

        try
        {
            this.stops.save(new RouteStop(order, request.type(), LocalDateTime.now(), order.getDriver(), address, note));
            // Send the INSERT now, so the trigger runs inside this method (not at commit time)
            this.entityManager.flush();
        }
        catch (DataAccessException | PersistenceException ex)
        {
            throw ruleBrokenOrRethrow(ex);
        }

        // The trigger changed status / completed_at in the database: read them back
        this.entityManager.refresh(order);
        return OrderResponse.from(order, this.stops.findAllByOrder_IdOrderByRecordedAtAsc(orderId));
    }

    // ---- Rules (the trigger checks them again; here they give a clear message first) ----

    private static void checkRouteOrder(OrderStatus status, StopType type)
    {
        if (type == StopType.DEPARTURE && status != OrderStatus.ASSIGNED)
        {
            throw new ConflictException("Departure can only be recorded for an ASSIGNED order (current status: "
                    + status + ")");
        }
        if (type != StopType.DEPARTURE && status != OrderStatus.IN_TRANSIT)
        {
            throw new ConflictException("Record the departure first: " + type
                    + " needs an order IN_TRANSIT (current status: " + status + ")");
        }
    }

    private static Address defaultAddress(TransportOrder order, StopType type)
    {
        return switch (type)
        {
            case DEPARTURE -> order.getPickupAddress();
            case ARRIVAL -> order.getDeliveryAddress();
            case STOPOVER -> null;
        };
    }

    /** A SIGNAL from the trigger becomes a readable 409; anything else stays a real error. */
    private static RuntimeException ruleBrokenOrRethrow(RuntimeException ex)
    {
        Throwable cause = NestedExceptionUtils.getMostSpecificCause(ex);
        if (cause instanceof SQLException sqlError && RULE_BROKEN.equals(sqlError.getSQLState()))
        {
            return new ConflictException(sqlError.getMessage());
        }
        return ex;
    }

    private TransportOrder findOwnOrder(Integer driverId, Integer orderId)
    {
        // An order of another driver is "not found": a driver never learns about other orders
        return this.orders.findByIdAndDriver_Id(orderId, driverId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
    }
}