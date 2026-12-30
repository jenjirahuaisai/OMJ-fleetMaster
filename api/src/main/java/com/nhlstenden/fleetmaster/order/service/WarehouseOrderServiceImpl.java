package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.account.repository.UserAccountRepository;
import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;
import com.nhlstenden.fleetmaster.order.repository.RouteStopRepository;
import com.nhlstenden.fleetmaster.order.repository.TransportOrderRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Service
public class WarehouseOrderServiceImpl implements WarehouseOrderService
{
    /** What the warehouse sees by default: orders still to load. */
    static final Set<OrderStatus> TO_LOAD = EnumSet.of(OrderStatus.PLANNED, OrderStatus.ASSIGNED);

    private final TransportOrderRepository orders;
    private final RouteStopRepository stops;
    private final UserAccountRepository users;

    public WarehouseOrderServiceImpl(TransportOrderRepository orders, RouteStopRepository stops,
                                     UserAccountRepository users)
    {
        this.orders = orders;
        this.stops = stops;
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(Integer companyId, Integer userId, OrderStatus status, Pageable pageable)
    {
        Integer warehouseId = myWarehouse(userId);
        Set<OrderStatus> statuses = (status == null) ? TO_LOAD : EnumSet.of(status);
        return PageResponse.from(this.orders
                .findAllByCompanyIdAndWarehouseLocationIdAndStatusIn(companyId, warehouseId, statuses, pageable)
                .map(OrderResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse get(Integer companyId, Integer userId, Integer orderId)
    {
        TransportOrder order = findOrderAtMyWarehouse(companyId, userId, orderId);
        return OrderResponse.from(order, this.stops.findAllByOrder_IdOrderByRecordedAtAsc(orderId));
    }

    @Override
    @Transactional
    public OrderResponse registerLoading(Integer companyId, Integer userId, Integer orderId)
    {
        TransportOrder order = findOrderAtMyWarehouse(companyId, userId, orderId);
        if (order.getLoadedAt() != null)
        {
            throw new ConflictException("Order " + orderId + " was already loaded at " + order.getLoadedAt());
        }
        // Loading needs a vehicle (ASSIGNED) and happens before the departure (IN_TRANSIT)
        if (order.getStatus() != OrderStatus.ASSIGNED)
        {
            throw new ConflictException("Only an ASSIGNED order can be loaded (current status: "
                    + order.getStatus() + ")");
        }
        order.registerLoaded(LocalDateTime.now());
        return OrderResponse.from(order); // saved automatically at the end of the transaction
    }

    // ---- Helpers ----

    private Integer myWarehouse(Integer userId)
    {
        Integer warehouseId = this.users.findById(userId).map(UserAccount::getLocationId).orElse(null);
        if (warehouseId == null)
        {
            throw new ConflictException("Your account is not linked to a warehouse; ask your administrator");
        }
        return warehouseId;
    }

    private TransportOrder findOrderAtMyWarehouse(Integer companyId, Integer userId, Integer orderId)
    {
        // An order of another warehouse or company is "not found"
        return this.orders.findByIdAndCompanyIdAndWarehouseLocationId(orderId, companyId, myWarehouse(userId))
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
    }
}