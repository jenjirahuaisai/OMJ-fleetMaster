package com.nhlstenden.fleetmaster.billing.controller;

import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;
import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security + web layer of the licence API: real SecurityConfig, controller and error handler,
 * but a fake LicenceService and a fake JWT (no database needed).
 */
@SpringBootTest
@AutoConfigureMockMvc
class LicenceControllerTests
{
    @Autowired private MockMvc mockMvc;

    @MockitoBean private LicenceService licenceService;

    /** A fake, already-validated token for company 1 with the given role (like JwtService creates). */
    private static JwtRequestPostProcessor as(String role)
    {
        return jwt().jwt(token -> token.claim("company_id", 1))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static LicenceResponse trialLicence()
    {
        return new LicenceResponse("BASIC", "Basic", new BigDecimal("49.00"), 5, 10, 50,
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 3, 1), true, null, null);
    }

    @Test
    void withoutTokenTheApiAnswers401InTheSharedFormat() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/licence"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void plannerMayNotSeeTheLicence() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/licence").with(as("PLANNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verify(this.licenceService, never()).getActiveLicence(anyInt());
    }

    @Test
    void adminGetsTheLicenceOfTheCompanyInTheToken() throws Exception
    {
        when(this.licenceService.getActiveLicence(1)).thenReturn(trialLicence());

        this.mockMvc.perform(get("/api/v1/licence").with(as("COMPANY_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.levelCode").value("BASIC"))
                .andExpect(jsonPath("$.maxVehicles").value(5))
                .andExpect(jsonPath("$.trial").value(true));

        verify(this.licenceService).getActiveLicence(1);
    }

    @Test
    void adminCanAskForXml() throws Exception
    {
        when(this.licenceService.getActiveLicence(1)).thenReturn(trialLicence());

        this.mockMvc.perform(get("/api/v1/licence").with(as("COMPANY_ADMIN")).accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML));
    }

    @Test
    void companyWithoutActiveLicenceGets404WithAReadableMessage() throws Exception
    {
        when(this.licenceService.getActiveLicence(1))
                .thenThrow(new NotFoundException("Your company has no active licence"));

        this.mockMvc.perform(get("/api/v1/licence").with(as("COMPANY_ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Your company has no active licence"));
    }

    // ---- Task 5: change licence level ----

    @Test
    void adminUpgradesToProfessional() throws Exception
    {
        when(this.licenceService.changeLevel(1, "PROFESSIONAL")).thenReturn(new LicenceResponse("PROFESSIONAL",
                "Professional", new BigDecimal("149.00"), 25, 50, 250, LocalDate.of(2026, 12, 10), null, false, null, null));

        this.mockMvc.perform(put("/api/v1/licence").with(as("COMPANY_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"levelCode\":\"PROFESSIONAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.levelCode").value("PROFESSIONAL"))
                .andExpect(jsonPath("$.trial").value(false));
    }

    @Test
    void unknownLevelIs400() throws Exception
    {
        this.mockMvc.perform(put("/api/v1/licence").with(as("COMPANY_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"levelCode\":\"GOLD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("levelCode"));

        verify(this.licenceService, never()).changeLevel(anyInt(), anyString());
    }

    @Test
    void plannerMayNotChangeTheLicence() throws Exception
    {
        this.mockMvc.perform(put("/api/v1/licence").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"levelCode\":\"BASIC\"}"))
                .andExpect(status().isForbidden());

        verify(this.licenceService, never()).changeLevel(anyInt(), anyString());
    }

    @Test
    void downgradeAboveTheLimitsIs409WithTheReason() throws Exception
    {
        when(this.licenceService.changeLevel(1, "BASIC")).thenThrow(new ConflictException(
                "Your company has 7 vehicles; the Basic licence allows at most 5. Remove vehicles first."));

        this.mockMvc.perform(put("/api/v1/licence").with(as("COMPANY_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"levelCode\":\"BASIC\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Your company has 7 vehicles; the Basic licence allows at most 5. Remove vehicles first."));
    }

    @Test
    void adminGetsThePriceList() throws Exception
    {
        when(this.licenceService.getLevels()).thenReturn(java.util.List.of(
                new com.nhlstenden.fleetmaster.billing.dto.LicenceLevelResponse("BASIC", "Basic",
                        new BigDecimal("49.00"), 5, 10, 50)));

        this.mockMvc.perform(get("/api/v1/licence/levels").with(as("COMPANY_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("BASIC"));
    }
}
