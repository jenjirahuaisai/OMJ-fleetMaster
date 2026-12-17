package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.common.exception.BadRequestException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceRequest;
import com.nhlstenden.fleetmaster.fleet.entity.Maintenance;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceResult;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceType;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.repository.MaintenanceRepository;
import com.nhlstenden.fleetmaster.fleet.repository.MaintenanceTypeRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleMaintenanceStatusRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Business rules of MaintenanceServiceImpl, tested without a database (repositories are mocks). */
@ExtendWith(MockitoExtension.class)
class MaintenanceServiceImplTests
{
    private static final int COMPANY = 1;
    private static final int VEHICLE = 10;
    private static final int TYPE = 3;

    @Mock
    private MaintenanceRepository maintenances;

    @Mock
    private MaintenanceTypeRepository maintenanceTypes;

    @Mock
    private VehicleRepository vehicles;

    @Mock
    private VehicleMaintenanceStatusRepository statuses;

    @InjectMocks
    private MaintenanceServiceImpl service;

    @Test
    void history_vehicleOfOtherCompany_throwsNotFound()
    {
        when(this.vehicles.existsByIdAndCompanyId(VEHICLE, COMPANY)).thenReturn(false);

        assertThatThrownBy(() -> this.service.history(COMPANY, VEHICLE, Pageable.unpaged()))
                .isInstanceOf(NotFoundException.class);
        verify(this.maintenances, never())
                .findAllByVehicle_IdAndVehicle_CompanyIdOrderByPerformedOnDesc(anyInt(), anyInt(), any());
    }

    @Test
    void add_unknownVehicle_throwsNotFound()
    {
        when(this.vehicles.findByIdAndCompanyId(VEHICLE, COMPANY)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.add(COMPANY, VEHICLE, mock(MaintenanceRequest.class)))
                .isInstanceOf(NotFoundException.class);
        verify(this.maintenances, never()).save(any());
    }

    @Test
    void add_unknownMaintenanceType_throwsBadRequest()
    {
        Vehicle vehicle = mock(Vehicle.class);
        MaintenanceRequest request = mock(MaintenanceRequest.class);
        when(this.vehicles.findByIdAndCompanyId(VEHICLE, COMPANY)).thenReturn(Optional.of(vehicle));
        when(request.maintenanceTypeId()).thenReturn(99);
        when(this.maintenanceTypes.findById(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.service.add(COMPANY, VEHICLE, request))
                .isInstanceOf(BadRequestException.class);
        verify(this.maintenances, never()).save(any());
    }

    @Test
    void add_beforeYearOfManufacture_throwsBadRequest()
    {
        Vehicle vehicle = mock(Vehicle.class);
        MaintenanceRequest request = this.validRequest(LocalDate.of(2019, 5, 1));
        when(this.vehicles.findByIdAndCompanyId(VEHICLE, COMPANY)).thenReturn(Optional.of(vehicle));
        when(this.maintenanceTypes.findById(any())).thenReturn(Optional.of(mock(MaintenanceType.class)));
        when(vehicle.getYearOfManufacture()).thenReturn(2020);

        assertThatThrownBy(() -> this.service.add(COMPANY, VEHICLE, request))
                .isInstanceOf(BadRequestException.class);
        verify(this.maintenances, never()).save(any());
    }

    @Test
    void add_failedInspection_setsVehicleOutOfService()
    {
        Vehicle vehicle = this.vehicleBuiltIn2020();
        MaintenanceRequest request = this.validRequest(LocalDate.of(2026, 12, 1));
        when(request.result()).thenReturn(MaintenanceResult.FAILED);
        when(vehicle.getStatus()).thenReturn(VehicleStatus.AVAILABLE); // any status except IN_USE

        this.service.add(COMPANY, VEHICLE, request);

        verify(vehicle).setStatus(VehicleStatus.OUT_OF_SERVICE);
        verify(this.maintenances).save(any(Maintenance.class));
    }

    @Test
    void add_failedInspectionWhileInUse_keepsStatus()
    {
        Vehicle vehicle = this.vehicleBuiltIn2020();
        MaintenanceRequest request = this.validRequest(LocalDate.of(2026, 12, 1));
        when(request.result()).thenReturn(MaintenanceResult.FAILED);
        when(vehicle.getStatus()).thenReturn(VehicleStatus.IN_USE);

        this.service.add(COMPANY, VEHICLE, request);

        verify(vehicle, never()).setStatus(any());
        verify(this.maintenances).save(any(Maintenance.class));
    }

    // ---- helpers ----

    private MaintenanceRequest validRequest(LocalDate performedOn)
    {
        MaintenanceRequest request = mock(MaintenanceRequest.class);
        when(request.maintenanceTypeId()).thenReturn(TYPE);
        when(request.performedOn()).thenReturn(performedOn);
        return request;
    }

    private Vehicle vehicleBuiltIn2020()
    {
        Vehicle vehicle = mock(Vehicle.class);
        when(this.vehicles.findByIdAndCompanyId(VEHICLE, COMPANY)).thenReturn(Optional.of(vehicle));
        when(this.maintenanceTypes.findById(any())).thenReturn(Optional.of(mock(MaintenanceType.class)));
        when(vehicle.getYearOfManufacture()).thenReturn(2020);
        when(this.maintenances.save(any(Maintenance.class))).thenAnswer(call -> call.getArgument(0));
        return vehicle;
    }
}