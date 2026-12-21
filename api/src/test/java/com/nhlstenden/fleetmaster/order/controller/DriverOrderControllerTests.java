package com.nhlstenden.fleetmaster.order.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.service.DriverOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Security + web layer of the driver API: real security and error handler, fake service and JWT. */
@SpringBootTest
@AutoConfigureMockMvc
class DriverOrderControllerTests
{
    @Autowired private MockMvc mockMvc;

    @MockitoBean private DriverOrderService driverOrderService;

    /** A fake token for user 5 of company 1 with the given role. */
    private static JwtRequestPostProcessor as(String role)
    {
        return jwt().jwt(token -> token.claim("company_id", 1).claim("user_id", 5))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static OrderResponse order(OrderStatus status)
    {
        return new OrderResponse(7, "IKEA Zwolle", null, null, "PALLETS", 2500,
                LocalDateTime.of(2026, 12, 22, 8, 0), LocalDateTime.of(2026, 12, 22, 12, 0), status,
                null, null, null, null, null, null, List.of());
    }

    @Test
    void withoutTokenTheApiAnswers401() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/my-orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aPlannerHasNoDriverOrders() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/my-orders").with(as("PLANNER")))
                .andExpect(status().isForbidden());

        verify(this.driverOrderService, never()).list(anyInt(), any(), any());
    }

    @Test
    void theDriverSeesHisOwnOrdersByTheUserIdInTheToken() throws Exception
    {
        when(this.driverOrderService.list(eq(5), eq(null), any()))
                .thenReturn(new PageResponse<>(List.of(order(OrderStatus.ASSIGNED)), 0, 20, 1, 1));

        this.mockMvc.perform(get("/api/v1/my-orders").with(as("DRIVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("ASSIGNED"));
    }

    @Test
    void recordingADepartureAnswers201WithTheUpdatedOrder() throws Exception
    {
        when(this.driverOrderService.recordStop(eq(5), eq(7), any())).thenReturn(order(OrderStatus.IN_TRANSIT));

        this.mockMvc.perform(post("/api/v1/my-orders/7/stops").with(as("DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"DEPARTURE\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/my-orders/7"))
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"));
    }

    @Test
    void anUnknownStopTypeIs400() throws Exception
    {
        this.mockMvc.perform(post("/api/v1/my-orders/7/stops").with(as("DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"LUNCH\"}"))
                .andExpect(status().isBadRequest());

        verify(this.driverOrderService, never()).recordStop(anyInt(), anyInt(), any());
    }

    @Test
    void arrivalBeforeDepartureIs409WithTheReason() throws Exception
    {
        when(this.driverOrderService.recordStop(eq(5), eq(7), any())).thenThrow(new ConflictException(
                "Record the departure first: ARRIVAL needs an order IN_TRANSIT (current status: ASSIGNED)"));

        this.mockMvc.perform(post("/api/v1/my-orders/7/stops").with(as("DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"ARRIVAL\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Record the departure first: ARRIVAL needs an order IN_TRANSIT (current status: ASSIGNED)"));
    }

    @Test
    void aTokenWithoutUserIdIsRefused() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/my-orders")
                        .with(jwt().jwt(token -> token.claim("company_id", 1))
                                .authorities(new SimpleGrantedAuthority("ROLE_DRIVER"))))
                .andExpect(status().isForbidden());
    }
}