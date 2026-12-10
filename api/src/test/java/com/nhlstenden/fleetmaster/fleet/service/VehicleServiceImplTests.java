package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.billing.service.LimitType;
import com.nhlstenden.fleetmaster.common.entity.LoadType;
import com.nhlstenden.fleetmaster.common.exception.BadRequestException;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.common.repository.LoadTypeRepository;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleRequest;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleType;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Business rules of VehicleServiceImpl, tested without a database (repositories are mocks). */
@ExtendWith(MockitoExtension.class)
class VehicleServiceImplTests
{
    private static final int COMPANY = 1;

    @Mock private VehicleRepository vehicles;
    @Mock private VehicleTypeRepository vehicleTypes;
    @Mock private LoadTypeRepository loadTypes;
    @Mock private LicenceService licenceService;

    @InjectMocks private VehicleServiceImpl service;

    private static VehicleRequest request(String plate, Set<Integer> loadTypeIds)
    {
        return new VehicleRequest(plate, 1200, 2021, 2, null, loadTypeIds);
    }

    @Test
    void createRejectsDuplicatePlateEvenWithOtherCaseAndSpaces()
    {
        when(this.vehicles.existsByLicencePlate("AB-123-C")).thenReturn(true);

        assertThatThrownBy(() -> this.service.create(COMPANY, request(" ab-123-c ", Set.of(1))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("AB-123-C");
        verify(this.vehicles, never()).save(any());
    }

    @Test
    void createStopsWhenTheLicenceIsFull()
    {
        when(this.vehicles.countByCompanyId(COMPANY)).thenReturn(5L);
        doThrow(new ConflictException("Licence limit reached"))
                .when(this.licenceService).checkCanAdd(COMPANY, LimitType.VEHICLES, 5L);

        assertThatThrownBy(() -> this.service.create(COMPANY, request("AB-123-C", Set.of(1))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Licence limit");
        verify(this.vehicles, never()).save(any());
    }

    @Test
    void refrigeratedLoadNeedsAVehicleTypeWithRefrigeration()
    {
        VehicleType van = mock(VehicleType.class);
        when(van.hasRefrigeration()).thenReturn(false);
        LoadType cold = mock(LoadType.class);
        when(cold.getCode()).thenReturn("REFRIGERATED");
        when(this.vehicleTypes.findById(2)).thenReturn(Optional.of(van));
        when(this.loadTypes.findAllById(Set.of(3))).thenReturn(List.of(cold));

        assertThatThrownBy(() -> this.service.create(COMPANY, request("XY-999-Z", Set.of(3))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("REFRIGERATED");
    }

    @Test
    void unknownLoadTypeIdIsReported()
    {
        when(this.vehicleTypes.findById(2)).thenReturn(Optional.of(mock(VehicleType.class)));
        LoadType general = mock(LoadType.class);
        when(general.getId()).thenReturn(1);
        Set<Integer> ids = Set.of(1, 99);
        when(this.loadTypes.findAllById(ids)).thenReturn(List.of(general));

        assertThatThrownBy(() -> this.service.create(COMPANY, request("AB-123-C", ids)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("99");
    }

    @Test
    void vehicleOfAnotherCompanyIsNotFound()
    {
        when(this.vehicles.findByIdAndCompanyId(1, 2)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.get(2, 1))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void vehicleInUseCannotBeDeleted()
    {
        Vehicle vehicle = new Vehicle(COMPANY, "AB-123-C", 1200, 2021, null);
        vehicle.setStatus(VehicleStatus.IN_USE);
        when(this.vehicles.findByIdAndCompanyId(1, COMPANY)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> this.service.delete(COMPANY, 1))
                .isInstanceOf(ConflictException.class);
        verify(this.vehicles, never()).delete(any());
    }

    @Test
    void canCarryChecksStatusCapacityAndLoadType()
    {
        LoadType general = mock(LoadType.class);
        when(general.getId()).thenReturn(1);
        Vehicle vehicle = new Vehicle(COMPANY, "AB-123-C", 1200, 2021, null);
        vehicle.setLoadTypes(Set.of(general));
        when(this.vehicles.findByIdAndCompanyId(1, COMPANY)).thenReturn(Optional.of(vehicle));

        assertThat(this.service.canCarry(COMPANY, 1, 1, 1000)).isTrue();   // fits
        assertThat(this.service.canCarry(COMPANY, 1, 1, 1300)).isFalse();  // too heavy
        assertThat(this.service.canCarry(COMPANY, 1, 3, 1000)).isFalse();  // wrong load type

        vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
        assertThat(this.service.canCarry(COMPANY, 1, 1, 1000)).isFalse();  // not available
    }
}