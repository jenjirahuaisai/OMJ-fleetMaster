package com.nhlstenden.fleetmaster.fleet.controller;

import com.nhlstenden.fleetmaster.common.dto.LookupResponse;
import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleResponse;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.service.MaintenanceService;
import com.nhlstenden.fleetmaster.fleet.service.VehicleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security + web layer of the vehicle API: real SecurityConfig, controller and error handler,
 * but a fake service and a fake JWT (no database needed).
 */
@SpringBootTest
@AutoConfigureMockMvc
class VehicleControllerTests
{
    private static final String VALID_VEHICLE = """
            {"licencePlate":"AB-123-C","loadCapacityKg":1200,"yearOfManufacture":2021,
             "vehicleTypeId":2,"loadTypeIds":[1]}""";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private VehicleService vehicleService;
    @MockitoBean private MaintenanceService maintenanceService;

    /** A fake, already-validated token for company 1 with the given role (like JwtService creates). */
    private static JwtRequestPostProcessor as(String role)
    {
        return jwt().jwt(token -> token.claim("company_id", 1))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static VehicleResponse sampleVehicle()
    {
        return new VehicleResponse(1, "AB-123-C", 1200, 2021, VehicleStatus.AVAILABLE,
                new LookupResponse(2, "VAN", "Light delivery van"), false, null, List.of());
    }

    // ---- 401 / 403: who may do what ----

    @Test
    void withoutTokenTheApiAnswers401InTheSharedFormat() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/vehicles"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void companyAdminMayNotSeeVehicles() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/vehicles").with(as("COMPANY_ADMIN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to do this"));
    }

    @Test
    void warehouseMayReadButNotCreate() throws Exception
    {
        when(this.vehicleService.list(eq(1), isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        this.mockMvc.perform(get("/api/v1/vehicles").with(as("WAREHOUSE")))
                .andExpect(status().isOk());

        this.mockMvc.perform(post("/api/v1/vehicles").with(as("WAREHOUSE"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_VEHICLE))
                .andExpect(status().isForbidden());
        verify(this.vehicleService, never()).create(any(), any());
    }

    // ---- Planner: happy path + validation ----

    @Test
    void plannerCreatesAVehicle201WithLocation() throws Exception
    {
        when(this.vehicleService.create(eq(1), any())).thenReturn(sampleVehicle());

        this.mockMvc.perform(post("/api/v1/vehicles").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_VEHICLE))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/vehicles/1")))
                .andExpect(jsonPath("$.licencePlate").value("AB-123-C"));
    }

    @Test
    void invalidInputGives400WithOneErrorPerField() throws Exception
    {
        String invalid = """
                {"licencePlate":"","loadCapacityKg":-5,"yearOfManufacture":2021,
                 "vehicleTypeId":2,"loadTypeIds":[1]}""";

        this.mockMvc.perform(post("/api/v1/vehicles").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
        verify(this.vehicleService, never()).create(any(), any());
    }

    // ---- JSON + XML ----

    @Test
    void vehicleCanBeReturnedAsXml() throws Exception
    {
        when(this.vehicleService.get(1, 1)).thenReturn(sampleVehicle());

        this.mockMvc.perform(get("/api/v1/vehicles/1").with(as("PLANNER")).accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML));
    }
}