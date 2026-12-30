package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.account.entity.AccountStatus;
import com.nhlstenden.fleetmaster.account.entity.AppRole;
import com.nhlstenden.fleetmaster.account.entity.Company;
import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.account.repository.UserAccountRepository;
import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.billing.service.LimitType;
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
import com.nhlstenden.fleetmaster.fleet.entity.VehicleType;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleRepository;
import com.nhlstenden.fleetmaster.order.dto.AddressRequest;
import com.nhlstenden.fleetmaster.order.dto.AssignmentRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;
import com.nhlstenden.fleetmaster.order.repository.RouteStopRepository;
import com.nhlstenden.fleetmaster.order.repository.TransportOrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests of the order rules: all repositories are Mockito mocks, so no database is needed.
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTests
{
    private static final int COMPANY = 1;
    private static final LocalDateTime PICKUP = LocalDateTime.of(2026, 12, 18, 8, 0);
    private static final LocalDateTime DELIVERY = LocalDateTime.of(2026, 12, 18, 12, 0);

    @Mock private TransportOrderRepository orders;
    @Mock private RouteStopRepository stops;
    @Mock private AddressRepository addresses;
    @Mock private LoadTypeRepository loadTypes;
    @Mock private LocationRepository locations;
    @Mock private VehicleRepository vehicles;
    @Mock private UserAccountRepository users;
    @Mock private LicenceService licenceService;

    @InjectMocks private OrderServiceImpl service;

    // ---- Test data helpers ----

    private static LoadType loadType(int id, String code)
    {
        LoadType loadType = mock(LoadType.class);
        lenient().when(loadType.getId()).thenReturn(id);
        lenient().when(loadType.getCode()).thenReturn(code);
        return loadType;
    }

    private static final LoadType GENERAL = loadType(1, "GENERAL");
    private static final LoadType REFRIGERATED = loadType(2, "REFRIGERATED");

    private static AddressRequest address(String street)
    {
        return new AddressRequest(street, "1", "9723 AB", "Groningen", "NL");
    }

    private static OrderRequest request(LocalDateTime pickup, LocalDateTime delivery, Integer warehouseId)
    {
        return new OrderRequest("  IKEA Zwolle ", address("Industrieweg"), address("Stationsplein"),
                1, 2500, pickup, delivery, warehouseId);
    }

    private static TransportOrder order(LoadType loadType, int weightKg)
    {
        return new TransportOrder(COMPANY, "IKEA Zwolle",
                new Address("Industrieweg", "10", "9723 AB", "Groningen", "NL"),
                new Address("Stationsplein", "2", "8011 CW", "Zwolle", "NL"),
                loadType, weightKg, PICKUP, DELIVERY, null);
    }

    /** A van of our company: 3500 kg, GENERAL loads only, refrigerated or not. */
    private static Vehicle vehicle(boolean refrigerated, VehicleStatus status, LoadType... loads)
    {
        VehicleType type = mock(VehicleType.class);
        lenient().when(type.hasRefrigeration()).thenReturn(refrigerated);
        Vehicle vehicle = new Vehicle(COMPANY, "NT-02-CD", 3500, 2021, type);
        vehicle.setStatus(status);
        vehicle.setLoadTypes(Set.of(loads));
        return vehicle;
    }

    /** A user of the given company with the given role, as the repository would return it. */
    private static UserAccount user(int companyId, String role)
    {
        Company company = mock(Company.class);
        lenient().when(company.getId()).thenReturn(companyId);
        AppRole appRole = mock(AppRole.class);
        lenient().when(appRole.getCode()).thenReturn(role);
        UserAccount user = mock(UserAccount.class);
        lenient().when(user.getCompany()).thenReturn(company);
        lenient().when(user.getRole()).thenReturn(appRole);
        lenient().when(user.getStatus()).thenReturn(AccountStatus.ACTIVE);
        lenient().when(user.getFullName()).thenReturn("Dirk Driver");
        return user;
    }

    private void orderExists(TransportOrder order)
    {
        when(this.orders.findByIdAndCompanyId(7, COMPANY)).thenReturn(Optional.of(order));
    }

    // ---- Create ----

    @Test
    void createSavesAPlannedOrderWithTrimmedCustomer()
    {
        when(this.orders.countByCompanyIdAndStatusIn(COMPANY, OrderStatus.ACTIVE)).thenReturn(3L);
        when(this.loadTypes.findById(1)).thenReturn(Optional.of(GENERAL));
        when(this.addresses.save(any(Address.class))).thenAnswer(call -> call.getArgument(0));
        when(this.orders.save(any(TransportOrder.class))).thenAnswer(call -> call.getArgument(0));

        OrderResponse response = this.service.create(COMPANY, request(PICKUP, DELIVERY, null));

        verify(this.licenceService).checkCanAdd(COMPANY, LimitType.ACTIVE_ORDERS, 3L);
        assertThat(response.status()).isEqualTo(OrderStatus.PLANNED);
        assertThat(response.customerName()).isEqualTo("IKEA Zwolle");
        assertThat(response.loadType()).isEqualTo("GENERAL");
    }

    @Test
    void createIsRefusedWhenTheLicenceIsFull()
    {
        when(this.orders.countByCompanyIdAndStatusIn(COMPANY, OrderStatus.ACTIVE)).thenReturn(50L);
        doThrow(new ConflictException("Licence limit reached"))
                .when(this.licenceService).checkCanAdd(eq(COMPANY), eq(LimitType.ACTIVE_ORDERS), anyLong());

        assertThatThrownBy(() -> this.service.create(COMPANY, request(PICKUP, DELIVERY, null)))
                .isInstanceOf(ConflictException.class);
        verify(this.orders, never()).save(any());
    }

    @Test
    void createRefusesDeliveryBeforePickup()
    {
        assertThatThrownBy(() -> this.service.create(COMPANY, request(DELIVERY, PICKUP, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("plannedDeliveryAt");
        verify(this.orders, never()).save(any());
    }

    @Test
    void createRefusesTheSamePickupAndDeliveryAddress()
    {
        OrderRequest sameAddress = new OrderRequest("IKEA", address("Markt"), address("Markt"),
                1, 100, PICKUP, DELIVERY, null);

        assertThatThrownBy(() -> this.service.create(COMPANY, sameAddress))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("different");
    }

    @Test
    void createRefusesAWarehouseOfAnotherCompany()
    {
        when(this.locations.existsByIdAndCompanyId(9, COMPANY)).thenReturn(false);

        assertThatThrownBy(() -> this.service.create(COMPANY, request(PICKUP, DELIVERY, 9)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("warehouseLocationId");
    }

    // ---- Read ----

    @Test
    void anOrderOfAnotherCompanyIsNotFound()
    {
        when(this.orders.findByIdAndCompanyId(7, COMPANY)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.get(COMPANY, 7)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void listWithAStatusUsesTheStatusFilter()
    {
        PageRequest firstPage = PageRequest.of(0, 20);
        when(this.orders.findAllByCompanyIdAndStatus(COMPANY, OrderStatus.PLANNED, firstPage))
                .thenReturn(new PageImpl<>(List.of(order(GENERAL, 100)), firstPage, 1));

        assertThat(this.service.list(COMPANY, OrderStatus.PLANNED, firstPage).totalElements()).isEqualTo(1);
    }

    // ---- Assign ----

    @Test
    void refrigeratedGoodsNeedARefrigeratedVehicle()
    {
        orderExists(order(REFRIGERATED, 1000));
        Vehicle van = vehicle(false, VehicleStatus.AVAILABLE, GENERAL);
        when(this.vehicles.findByIdAndCompanyId(3, COMPANY)).thenReturn(Optional.of(van));

        assertThatThrownBy(() -> this.service.assign(COMPANY, 7, new AssignmentRequest(3, 5)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("refrigerated vehicle");
    }

    @Test
    void aLoadHeavierThanTheVehicleIsRefused()
    {
        orderExists(order(GENERAL, 5000));
        Vehicle van = vehicle(false, VehicleStatus.AVAILABLE, GENERAL);
        when(this.vehicles.findByIdAndCompanyId(3, COMPANY)).thenReturn(Optional.of(van));

        assertThatThrownBy(() -> this.service.assign(COMPANY, 7, new AssignmentRequest(3, 5)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("heavier");
    }

    @Test
    void aVehicleOutOfServiceCannotBeAssigned()
    {
        orderExists(order(GENERAL, 1000));
        Vehicle broken = vehicle(false, VehicleStatus.OUT_OF_SERVICE, GENERAL);
        when(this.vehicles.findByIdAndCompanyId(3, COMPANY)).thenReturn(Optional.of(broken));

        assertThatThrownBy(() -> this.service.assign(COMPANY, 7, new AssignmentRequest(3, 5)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("OUT_OF_SERVICE");
    }

    @Test
    void onlyADriverCanBeAssigned()
    {
        orderExists(order(GENERAL, 1000));
        Vehicle van = vehicle(false, VehicleStatus.AVAILABLE, GENERAL);
        when(this.vehicles.findByIdAndCompanyId(3, COMPANY)).thenReturn(Optional.of(van));
        UserAccount planner = user(COMPANY, "PLANNER");
        when(this.users.findById(5)).thenReturn(Optional.of(planner));

        assertThatThrownBy(() -> this.service.assign(COMPANY, 7, new AssignmentRequest(3, 5)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not an active driver");
    }

    @Test
    void aDriverOfAnotherCompanyDoesNotExistForUs()
    {
        orderExists(order(GENERAL, 1000));
        Vehicle van = vehicle(false, VehicleStatus.AVAILABLE, GENERAL);
        when(this.vehicles.findByIdAndCompanyId(3, COMPANY)).thenReturn(Optional.of(van));
        UserAccount otherDriver = user(2, "DRIVER");
        when(this.users.findById(5)).thenReturn(Optional.of(otherDriver));

        assertThatThrownBy(() -> this.service.assign(COMPANY, 7, new AssignmentRequest(3, 5)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("driverId 5");
    }

    @Test
    void assignSetsVehicleDriverAndStatus()
    {
        TransportOrder order = order(GENERAL, 1000);
        orderExists(order);
        Vehicle van = vehicle(false, VehicleStatus.AVAILABLE, GENERAL);
        when(this.vehicles.findByIdAndCompanyId(3, COMPANY)).thenReturn(Optional.of(van));
        UserAccount driver = user(COMPANY, "DRIVER");
        when(this.users.findById(5)).thenReturn(Optional.of(driver));

        OrderResponse response = this.service.assign(COMPANY, 7, new AssignmentRequest(3, 5));

        assertThat(response.status()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(order.getVehicle()).isSameAs(van);
        assertThat(order.getDriver()).isSameAs(driver);
    }

    // ---- Update and cancel ----

    @Test
    void updateChecksTheNewLoadAgainstTheAssignedVehicle()
    {
        TransportOrder order = order(GENERAL, 1000);
        order.assign(vehicle(false, VehicleStatus.AVAILABLE, GENERAL), user(COMPANY, "DRIVER"));
        orderExists(order);
        when(this.loadTypes.findById(1)).thenReturn(Optional.of(GENERAL));
        OrderRequest heavier = new OrderRequest("IKEA", address("A"), address("B"), 1, 9000,
                PICKUP, DELIVERY, null);

        assertThatThrownBy(() -> this.service.update(COMPANY, 7, heavier))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("heavier");
    }

    @Test
    void cancelKeepsTheOrderAsCancelled()
    {
        TransportOrder order = order(GENERAL, 1000);
        orderExists(order);

        assertThat(this.service.cancel(COMPANY, 7).status()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void aCancelledOrderCannotBeChangedAgain()
    {
        TransportOrder order = order(GENERAL, 1000);
        order.cancel();
        orderExists(order);

        assertThatThrownBy(() -> this.service.cancel(COMPANY, 7))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CANCELLED");
    }
}