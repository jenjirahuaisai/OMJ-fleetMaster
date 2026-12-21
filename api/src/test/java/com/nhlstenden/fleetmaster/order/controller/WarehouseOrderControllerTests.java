package com.nhlstenden.fleetmaster.order.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.service.WarehouseOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Security + web layer of the warehouse API: real security and error handler, fake service and JWT. */
@SpringBootTest
@AutoConfigureMockMvc
class WarehouseOrderControllerTests
{
    @Autowired private MockMvc mockMvc;

    @MockitoBean private WarehouseOrderService warehouseOrderService;

    /** A fake token for user 8 of company 1 with the given role. */
    private static JwtRequestPostProcessor as(String role)
    {
        return jwt().jwt(token -> token.claim("company_id", 1).claim("user_id", 8))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static OrderResponse order(LocalDateTime loadedAt)
    {
        return new OrderResponse(7, "IKEA Zwolle", null, null, "PALLETS", 2500,
                LocalDateTime.of(2026, 12, 22, 8, 0), LocalDateTime.of(2026, 12, 22, 12, 0), OrderStatus.ASSIGNED,
                null, null, 3, loadedAt, null, null, List.of());
    }

    @Test
    void withoutTokenTheApiAnswers401() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/warehouse/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aDriverCannotUseTheWarehouseView() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/warehouse/orders").with(as("DRIVER")))
                .andExpect(status().isForbidden());

        verify(this.warehouseOrderService, never()).list(anyInt(), anyInt(), any(), any());
    }

    @Test
    void theWarehouseSeesTheOrdersAtItsDepot() throws Exception
    {
        when(this.warehouseOrderService.list(eq(1), eq(8), eq(null), any()))
                .thenReturn(new PageResponse<>(List.of(order(null)), 0, 20, 1, 1));

        this.mockMvc.perform(get("/api/v1/warehouse/orders").with(as("WAREHOUSE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].warehouseLocationId").value(3));
    }

    @Test
    void registeringLoadingAnswers200WithLoadedAt() throws Exception
    {
        when(this.warehouseOrderService.registerLoading(1, 8, 7))
                .thenReturn(order(LocalDateTime.of(2026, 12, 22, 7, 45)));

        this.mockMvc.perform(post("/api/v1/warehouse/orders/7/loading").with(as("WAREHOUSE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loadedAt").exists());
    }

    @Test
    void loadingTwiceIs409WithTheReason() throws Exception
    {
        when(this.warehouseOrderService.registerLoading(1, 8, 7))
                .thenThrow(new ConflictException("Order 7 was already loaded at 2026-12-22T07:45"));

        this.mockMvc.perform(post("/api/v1/warehouse/orders/7/loading").with(as("WAREHOUSE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Order 7 was already loaded at 2026-12-22T07:45"));
    }
}