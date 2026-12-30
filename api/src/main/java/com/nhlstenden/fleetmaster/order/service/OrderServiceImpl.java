package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.account.entity.AccountStatus;
import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.account.repository.UserAccountRepository;
import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.billing.service.LimitType;
import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.entity.LoadType;
import com.nhlstenden.fleetmaster.common.exception.BadRequestException;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.common.repository.AddressRepository;
import com.nhlstenden.fleetmaster.common.repository.LoadTypeRepository;
import com.nhlstenden.fleetmaster.common.repository.LocationRepository;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleRepository;
import com.nhlstenden.fleetmaster.order.dto.AssignmentRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;
import com.nhlstenden.fleetmaster.order.repository.RouteStopRepository;
import com.nhlstenden.fleetmaster.order.repository.TransportOrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The order rules. The database checks most of them again (CHECK constraints, triggers V301):
 * the service checks first so the user gets a clear message; the database is the safety net.
 */
@Service
public class OrderServiceImpl implements OrderService
{
    private static final String REFRIGERATED = "REFRIGERATED";
    private static final String DRIVER_ROLE = "DRIVER";

    private final TransportOrderRepository orders;
    private final RouteStopRepository stops;
    private final AddressRepository addresses;
    private final LoadTypeRepository loadTypes;
    private final LocationRepository locations;
    private final VehicleRepository vehicles;
    private final UserAccountRepository users;
    private final LicenceService licenceService;

    public OrderServiceImpl(TransportOrderRepository orders, RouteStopRepository stops,
                            AddressRepository addresses, LoadTypeRepository loadTypes,
                            LocationRepository locations, VehicleRepository vehicles,
                            UserAccountRepository users, LicenceService licenceService)
    {
        this.orders = orders;
        this.stops = stops;
        this.addresses = addresses;
        this.loadTypes = loadTypes;
        this.locations = locations;
        this.vehicles = vehicles;
        this.users = users;
        this.licenceService = licenceService;
    }

    // ---- Read ----

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(Integer companyId, OrderStatus status, Pageable pageable)
    {
        Page<TransportOrder> page = (status == null)
                ? this.orders.findAllByCompanyId(companyId, pageable)
                : this.orders.findAllByCompanyIdAndStatus(companyId, status, pageable);
        return PageResponse.from(page.map(OrderResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse get(Integer companyId, Integer orderId)
    {
        TransportOrder order = findOwnOrder(companyId, orderId);
        return OrderResponse.from(order, this.stops.findAllByOrder_IdOrderByRecordedAtAsc(orderId));
    }

    // ---- Write ----

    @Override
    @Transactional
    public OrderResponse create(Integer companyId, OrderRequest request)
    {
        // Use case: the licence level limits the number of active orders (409 if full)
        this.licenceService.checkCanAdd(companyId, LimitType.ACTIVE_ORDERS,
                this.orders.countByCompanyIdAndStatusIn(companyId, OrderStatus.ACTIVE));

        checkDetails(companyId, request);
        LoadType loadType = findLoadType(request.loadTypeId());
        Address pickup = this.addresses.save(request.pickupAddress().toEntity());
        Address delivery = this.addresses.save(request.deliveryAddress().toEntity());

        TransportOrder order = new TransportOrder(companyId, request.customerName().trim(), pickup, delivery,
                loadType, request.weightKg(), request.plannedPickupAt(), request.plannedDeliveryAt(),
                request.warehouseLocationId());
        return OrderResponse.from(this.orders.save(order));
    }

    @Override
    @Transactional
    public OrderResponse update(Integer companyId, Integer orderId, OrderRequest request)
    {
        TransportOrder order = findOwnOrder(companyId, orderId);
        requireChangeable(order);
        checkDetails(companyId, request);
        LoadType loadType = findLoadType(request.loadTypeId());

        // Already assigned? The new load must still fit the chosen vehicle.
        if (order.getVehicle() != null)
        {
            checkVehicleFits(order.getVehicle(), loadType, request.weightKg());
        }

        // New address rows: an address may be shared, and the API cannot delete addresses (V302)
        Address pickup = this.addresses.save(request.pickupAddress().toEntity());
        Address delivery = this.addresses.save(request.deliveryAddress().toEntity());

        order.changeDetails(request.customerName().trim(), pickup, delivery, loadType, request.weightKg(),
                request.plannedPickupAt(), request.plannedDeliveryAt(), request.warehouseLocationId());
        return OrderResponse.from(order); // saved automatically at the end of the transaction
    }

    @Override
    @Transactional
    public OrderResponse assign(Integer companyId, Integer orderId, AssignmentRequest request)
    {
        TransportOrder order = findOwnOrder(companyId, orderId);
        requireChangeable(order);

        // Another company's vehicle or driver is "does not exist" for this company
        Vehicle vehicle = this.vehicles.findByIdAndCompanyId(request.vehicleId(), companyId)
                .orElseThrow(() -> new BadRequestException("vehicleId " + request.vehicleId() + " does not exist"));
        if (vehicle.getStatus() == VehicleStatus.OUT_OF_SERVICE || vehicle.getStatus() == VehicleStatus.IN_MAINTENANCE)
        {
            throw new ConflictException("Vehicle " + vehicle.getLicencePlate() + " is " + vehicle.getStatus()
                    + " and cannot be assigned");
        }
        checkVehicleFits(vehicle, order.getLoadType(), order.getWeightKg());

        UserAccount driver = this.users.findById(request.driverId())
                .filter(user -> user.getCompany().getId().equals(companyId))
                .orElseThrow(() -> new BadRequestException("driverId " + request.driverId() + " does not exist"));
        if (!DRIVER_ROLE.equals(driver.getRole().getCode()) || driver.getStatus() != AccountStatus.ACTIVE)
        {
            throw new ConflictException(driver.getFullName() + " is not an active driver");
        }

        order.assign(vehicle, driver);
        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public OrderResponse cancel(Integer companyId, Integer orderId)
    {
        TransportOrder order = findOwnOrder(companyId, orderId);
        requireChangeable(order);
        order.cancel();
        return OrderResponse.from(order);
    }

    // ---- Rules ----

    private void checkDetails(Integer companyId, OrderRequest request)
    {
        if (request.plannedDeliveryAt().isBefore(request.plannedPickupAt()))
        {
            throw new BadRequestException("plannedDeliveryAt cannot be before plannedPickupAt");
        }
        if (request.pickupAddress().equals(request.deliveryAddress()))
        {
            throw new BadRequestException("pickupAddress and deliveryAddress must be different");
        }
        if (request.warehouseLocationId() != null
                && !this.locations.existsByIdAndCompanyId(request.warehouseLocationId(), companyId))
        {
            throw new BadRequestException("warehouseLocationId " + request.warehouseLocationId() + " does not exist");
        }
    }

    /** Use case: refrigerated goods need a refrigerated vehicle; the vehicle must carry this load and weight. */
    private void checkVehicleFits(Vehicle vehicle, LoadType loadType, int weightKg)
    {
        if (REFRIGERATED.equals(loadType.getCode()) && !vehicle.getVehicleType().hasRefrigeration())
        {
            throw new ConflictException("Refrigerated goods need a refrigerated vehicle; "
                    + vehicle.getLicencePlate() + " has no refrigeration");
        }
        boolean carriesLoad = vehicle.getLoadTypes().stream().anyMatch(lt -> lt.getId().equals(loadType.getId()));
        if (!carriesLoad)
        {
            throw new ConflictException("Vehicle " + vehicle.getLicencePlate() + " cannot carry "
                    + loadType.getCode() + " loads");
        }
        if (weightKg > vehicle.getLoadCapacityKg())
        {
            throw new ConflictException("The load (" + weightKg + " kg) is heavier than vehicle "
                    + vehicle.getLicencePlate() + " can carry (" + vehicle.getLoadCapacityKg() + " kg)");
        }
    }

    private void requireChangeable(TransportOrder order)
    {
        if (!order.getStatus().isChangeable())
        {
            throw new ConflictException("Order " + order.getId() + " is " + order.getStatus()
                    + " and can no longer be changed");
        }
    }

    private TransportOrder findOwnOrder(Integer companyId, Integer orderId)
    {
        // Another company's order is "not found" (404), so we never reveal that it exists
        return this.orders.findByIdAndCompanyId(orderId, companyId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
    }

    private LoadType findLoadType(Integer loadTypeId)
    {
        return this.loadTypes.findById(loadTypeId)
                .orElseThrow(() -> new BadRequestException("loadTypeId " + loadTypeId + " does not exist"));
    }
}