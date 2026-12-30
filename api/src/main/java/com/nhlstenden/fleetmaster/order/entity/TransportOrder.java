package com.nhlstenden.fleetmaster.order.entity;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.entity.LoadType;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A transport order of one company (table transport_order, V300).
 * The database checks the rules again with CHECK constraints and triggers (V301);
 * the service checks them first to give friendly messages.
 */
@Entity
@Table(name = "transport_order")
public class TransportOrder
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Integer id;

    // updatable = false: an order never moves to another company (the trigger checks it too)
    @Column(name = "company_id", nullable = false, updatable = false)
    private Integer companyId;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pickup_address_id", nullable = false)
    private Address pickupAddress;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_address_id", nullable = false)
    private Address deliveryAddress;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "load_type_id", nullable = false)
    private LoadType loadType;

    @Column(name = "weight_kg", nullable = false)
    private int weightKg;

    @Column(name = "planned_pickup_at", nullable = false)
    private LocalDateTime plannedPickupAt;

    @Column(name = "planned_delivery_at", nullable = false)
    private LocalDateTime plannedDeliveryAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_user_id")
    private UserAccount driver;

    @Column(name = "warehouse_location_id")
    private Integer warehouseLocationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PLANNED;

    @Column(name = "loaded_at")
    private LocalDateTime loadedAt;

    // Filled by the database (DEFAULT CURRENT_TIMESTAMP), never written by Java
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // Filled by the trigger on ARRIVAL (V301), never written by Java
    @Column(name = "completed_at", insertable = false, updatable = false)
    private LocalDateTime completedAt;

    protected TransportOrder()
    {
        // required by JPA
    }

    public TransportOrder(Integer companyId, String customerName, Address pickupAddress, Address deliveryAddress,
                          LoadType loadType, int weightKg, LocalDateTime plannedPickupAt,
                          LocalDateTime plannedDeliveryAt, Integer warehouseLocationId)
    {
        this.companyId = companyId;
        this.status = OrderStatus.PLANNED;
        changeDetails(customerName, pickupAddress, deliveryAddress, loadType, weightKg,
                plannedPickupAt, plannedDeliveryAt, warehouseLocationId);
    }

    // ---- Behaviour: the service checks the rules, the entity only changes its own fields ----

    public void changeDetails(String customerName, Address pickupAddress, Address deliveryAddress, LoadType loadType,
                              int weightKg, LocalDateTime plannedPickupAt, LocalDateTime plannedDeliveryAt,
                              Integer warehouseLocationId)
    {
        this.customerName = customerName;
        this.pickupAddress = pickupAddress;
        this.deliveryAddress = deliveryAddress;
        this.loadType = loadType;
        this.weightKg = weightKg;
        this.plannedPickupAt = plannedPickupAt;
        this.plannedDeliveryAt = plannedDeliveryAt;
        this.warehouseLocationId = warehouseLocationId;
    }

    public void assign(Vehicle vehicle, UserAccount driver)
    {
        this.vehicle = vehicle;
        this.driver = driver;
        this.status = OrderStatus.ASSIGNED;
    }

    public void cancel()
    {
        this.status = OrderStatus.CANCELLED;
    }

    public void registerLoaded(LocalDateTime when)
    {
        this.loadedAt = when;
    }

    // ---- Getters ----

    public Integer getId()
    {
        return this.id;
    }

    public Integer getCompanyId()
    {
        return this.companyId;
    }

    public String getCustomerName()
    {
        return this.customerName;
    }

    public Address getPickupAddress()
    {
        return this.pickupAddress;
    }

    public Address getDeliveryAddress()
    {
        return this.deliveryAddress;
    }

    public LoadType getLoadType()
    {
        return this.loadType;
    }

    public int getWeightKg()
    {
        return this.weightKg;
    }

    public LocalDateTime getPlannedPickupAt()
    {
        return this.plannedPickupAt;
    }

    public LocalDateTime getPlannedDeliveryAt()
    {
        return this.plannedDeliveryAt;
    }

    public Vehicle getVehicle()
    {
        return this.vehicle;
    }

    public UserAccount getDriver()
    {
        return this.driver;
    }

    public Integer getWarehouseLocationId()
    {
        return this.warehouseLocationId;
    }

    public OrderStatus getStatus()
    {
        return this.status;
    }

    public LocalDateTime getLoadedAt()
    {
        return this.loadedAt;
    }

    public LocalDateTime getCreatedAt()
    {
        return this.createdAt;
    }

    public LocalDateTime getCompletedAt()
    {
        return this.completedAt;
    }
}
