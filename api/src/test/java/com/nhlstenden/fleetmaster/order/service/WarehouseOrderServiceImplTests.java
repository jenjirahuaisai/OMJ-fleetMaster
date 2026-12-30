package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.account.repository.UserAccountRepository;
import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.entity.LoadType;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Unit tests of the warehouse rules: repositories are Mockito mocks (no database).
@ExtendWith(MockitoExtension.class)
class WarehouseOrderServiceImplTests
{
    private static final int COMPANY = 1;
    private static final int USER = 8;
    private static final int DEPOT = 3;

    @Mock private TransportOrderRepository orders;
    @Mock private RouteStopRepository stops;
    @Mock private UserAccountRepository users;

    @InjectMocks private WarehouseOrderServiceImpl service;

    private TransportOrder order(boolean assigned)
    {
        LoadType pallets = mock(LoadType.class);
        lenient().when(pallets.getCode()).thenReturn("PALLETS");
        TransportOrder order = new TransportOrder(COMPANY, "IKEA Zwolle",
                new Address("Industrieweg", "10", "9723 AB", "Groningen", "NL"),
                new Address("Stationsplein", "2", "8011 CW", "Zwolle", "NL"),
                pallets, 2500, LocalDateTime.of(2026, 12, 22, 8, 0), LocalDateTime.of(2026, 12, 22, 12, 0), DEPOT);
        if (assigned)
        {
            order.assign(mock(Vehicle.class), mock(UserAccount.class));
        }
        return order;
    }

    /** The logged-in warehouse employee works at the given location (null = none). */
    private void iWorkAt(Integer locationId)
    {
        UserAccount me = mock(UserAccount.class);
        when(me.getLocationId()).thenReturn(locationId);
        when(this.users.findById(USER)).thenReturn(Optional.of(me));
    }

    private void orderAtMyDepot(TransportOrder order)
    {
        when(this.orders.findByIdAndCompanyIdAndWarehouseLocationId(7, COMPANY, DEPOT)).thenReturn(Optional.of(order));
    }

    @Test
    void withoutStatusTheWarehouseSeesTheOrdersStillToLoadAtItsOwnDepot()
    {
        iWorkAt(DEPOT);
        PageRequest firstPage = PageRequest.of(0, 20);
        TransportOrder toLoad = order(true);
        when(this.orders.findAllByCompanyIdAndWarehouseLocationIdAndStatusIn(
                COMPANY, DEPOT, WarehouseOrderServiceImpl.TO_LOAD, firstPage))
                .thenReturn(new PageImpl<>(List.of(toLoad), firstPage, 1));

        assertThat(this.service.list(COMPANY, USER, null, firstPage).totalElements()).isEqualTo(1);
    }

    @Test
    void anAccountWithoutWarehouseGetsAClearMessage()
    {
        iWorkAt(null);

        assertThatThrownBy(() -> this.service.list(COMPANY, USER, null, PageRequest.of(0, 20)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not linked to a warehouse");
    }

    @Test
    void anOrderOfAnotherWarehouseIsNotFound()
    {
        iWorkAt(DEPOT);
        when(this.orders.findByIdAndCompanyIdAndWarehouseLocationId(7, COMPANY, DEPOT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.get(COMPANY, USER, 7)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void loadingAnAssignedOrderSetsLoadedAt()
    {
        iWorkAt(DEPOT);
        TransportOrder order = order(true);
        orderAtMyDepot(order);

        this.service.registerLoading(COMPANY, USER, 7);

        assertThat(order.getLoadedAt()).isNotNull();
    }

    @Test
    void anOrderWithoutVehicleCannotBeLoaded()
    {
        iWorkAt(DEPOT);
        orderAtMyDepot(order(false)); // still PLANNED

        assertThatThrownBy(() -> this.service.registerLoading(COMPANY, USER, 7))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ASSIGNED");
    }

    @Test
    void anOrderCannotBeLoadedTwice()
    {
        iWorkAt(DEPOT);
        TransportOrder order = order(true);
        order.registerLoaded(LocalDateTime.of(2026, 12, 22, 7, 30));
        orderAtMyDepot(order);

        assertThatThrownBy(() -> this.service.registerLoading(COMPANY, USER, 7))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already loaded");
    }

    @Test
    void cancellingKeepsStatusVisibleToTheWarehouse()
    {
        iWorkAt(DEPOT);
        TransportOrder order = order(false);
        order.cancel();
        orderAtMyDepot(order);

        assertThat(this.service.get(COMPANY, USER, 7).status()).isEqualTo(OrderStatus.CANCELLED);
    }
}