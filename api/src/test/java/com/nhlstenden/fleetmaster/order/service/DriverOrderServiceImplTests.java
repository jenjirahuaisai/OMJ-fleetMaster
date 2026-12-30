package com.nhlstenden.fleetmaster.order.service;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.entity.LoadType;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.common.repository.AddressRepository;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.order.dto.RouteStopRequest;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.entity.RouteStop;
import com.nhlstenden.fleetmaster.order.entity.StopType;
import com.nhlstenden.fleetmaster.order.entity.TransportOrder;
import com.nhlstenden.fleetmaster.order.repository.RouteStopRepository;
import com.nhlstenden.fleetmaster.order.repository.TransportOrderRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.jpa.JpaSystemException;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests of the driver rules: repositories and EntityManager are Mockito mocks (no database).
@ExtendWith(MockitoExtension.class)
class DriverOrderServiceImplTests
{
    private static final int DRIVER = 5;

    @Mock private TransportOrderRepository orders;
    @Mock private RouteStopRepository stops;
    @Mock private AddressRepository addresses;
    @Mock private EntityManager entityManager;

    @InjectMocks private DriverOrderServiceImpl service;

    private final Address pickup = new Address("Industrieweg", "10", "9723 AB", "Groningen", "NL");
    private final Address delivery = new Address("Stationsplein", "2", "8011 CW", "Zwolle", "NL");
    private final UserAccount driver = mock(UserAccount.class);

    private TransportOrder order(boolean assigned)
    {
        LoadType general = mock(LoadType.class);
        lenient().when(general.getCode()).thenReturn("GENERAL");
        TransportOrder order = new TransportOrder(1, "IKEA Zwolle", this.pickup, this.delivery, general, 1000,
                LocalDateTime.of(2026, 12, 22, 8, 0), LocalDateTime.of(2026, 12, 22, 12, 0), null);
        if (assigned)
        {
            order.assign(mock(Vehicle.class), this.driver);
        }
        return order;
    }

    private void myOrderIs(TransportOrder order)
    {
        when(this.orders.findByIdAndDriver_Id(7, DRIVER)).thenReturn(Optional.of(order));
    }

    @Test
    void withoutStatusTheDriverSeesTheOrdersStillToDrive()
    {
        PageRequest firstPage = PageRequest.of(0, 20);
        TransportOrder myOrder = order(true); // build it first: order() stubs a mock itself
        when(this.orders.findAllByDriver_IdAndStatusIn(DRIVER, DriverOrderServiceImpl.TO_DRIVE, firstPage))
                .thenReturn(new PageImpl<>(List.of(myOrder), firstPage, 1));

        assertThat(this.service.list(DRIVER, null, firstPage).totalElements()).isEqualTo(1);
    }

    @Test
    void anOrderOfAnotherDriverIsNotFound()
    {
        when(this.orders.findByIdAndDriver_Id(7, DRIVER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.get(DRIVER, 7)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void departureIsRecordedAtThePickupAddressAndTheOrderIsReadBack()
    {
        TransportOrder order = order(true);
        myOrderIs(order);

        this.service.recordStop(DRIVER, 7, new RouteStopRequest(StopType.DEPARTURE, null, "  "));

        ArgumentCaptor<RouteStop> saved = ArgumentCaptor.forClass(RouteStop.class);
        verify(this.stops).save(saved.capture());
        assertThat(saved.getValue().getStopType()).isEqualTo(StopType.DEPARTURE);
        assertThat(saved.getValue().getAddress()).isSameAs(this.pickup);
        assertThat(saved.getValue().getRecordedBy()).isSameAs(this.driver);
        assertThat(saved.getValue().getNote()).isNull();
        // The trigger changed the status in the database: flush, then read it back
        verify(this.entityManager).flush();
        verify(this.entityManager).refresh(order);
    }

    @Test
    void departureOfAnOrderWithoutVehicleAndDriverIsRefused()
    {
        myOrderIs(order(false)); // still PLANNED

        assertThatThrownBy(() -> this.service.recordStop(DRIVER, 7, new RouteStopRequest(StopType.DEPARTURE, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ASSIGNED");
        verify(this.stops, never()).save(any());
    }

    @Test
    void arrivalBeforeDepartureIsRefused()
    {
        myOrderIs(order(true)); // ASSIGNED, not left yet

        assertThatThrownBy(() -> this.service.recordStop(DRIVER, 7, new RouteStopRequest(StopType.ARRIVAL, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("departure first");
        verify(this.stops, never()).save(any());
    }

    @Test
    void aRefusalOfTheTriggerBecomesA409WithItsMessage()
    {
        myOrderIs(order(true));
        SQLException signal = new SQLException("Only the assigned driver can record the route of this order", "45000");
        when(this.stops.save(any(RouteStop.class))).thenThrow(new JpaSystemException(new RuntimeException(signal)));

        assertThatThrownBy(() -> this.service.recordStop(DRIVER, 7, new RouteStopRequest(StopType.DEPARTURE, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Only the assigned driver can record the route of this order");
        verify(this.entityManager, never()).refresh(any());
    }
}