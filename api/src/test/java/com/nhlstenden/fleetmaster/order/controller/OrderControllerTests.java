package com.nhlstenden.fleetmaster.order.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.order.dto.AddressResponse;
import com.nhlstenden.fleetmaster.order.dto.AssignmentRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.service.OrderService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security + web layer of the orders API: real SecurityConfig, controller and error handler,
 * a fake OrderService and a fake JWT (no database needed).
 */
@SpringBootTest
@AutoConfigureMockMvc
class OrderControllerTests
{
    private static final String VALID_ORDER = """
            {
              "customerName": "IKEA Zwolle",
              "pickupAddress":   {"street": "Industrieweg",  "houseNumber": "10", "postalCode": "9723 AB", "city": "Groningen", "countryCode": "NL"},
              "deliveryAddress": {"street": "Stationsplein", "houseNumber": "2",  "postalCode": "8011 CW", "city": "Zwolle",    "countryCode": "NL"},
              "loadTypeId": 1,
              "weightKg": 2500,
              "plannedPickupAt": "2026-12-18T08:00:00",
              "plannedDeliveryAt": "2026-12-18T12:00:00"
            }
            """;

    @Autowired private MockMvc mockMvc;

    @MockitoBean private OrderService orderService;

    /** A fake token for company 1 with the given role (like JwtService creates). */
    private static JwtRequestPostProcessor as(String role)
    {
        return jwt().jwt(token -> token.claim("company_id", 1))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static OrderResponse order(OrderStatus status)
    {
        AddressResponse groningen = new AddressResponse("Industrieweg", "10", "9723 AB", "Groningen", "NL", null, null);
        AddressResponse zwolle = new AddressResponse("Stationsplein", "2", "8011 CW", "Zwolle", "NL", null, null);
        return new OrderResponse(7, "IKEA Zwolle", groningen, zwolle, "PALLETS", 2500,
                LocalDateTime.of(2026, 12, 18, 8, 0), LocalDateTime.of(2026, 12, 18, 12, 0), status,
                null, null, null, null, null, null, List.of());
    }

    @Test
    void withoutTokenTheApiAnswers401() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void aDriverCannotManageOrders() throws Exception
    {
        this.mockMvc.perform(get("/api/v1/orders").with(as("DRIVER")))
                .andExpect(status().isForbidden());

        verify(this.orderService, never()).list(anyInt(), any(), any());
    }

    @Test
    void plannerGetsAPageOfOrders() throws Exception
    {
        when(this.orderService.list(eq(1), eq(OrderStatus.PLANNED), any()))
                .thenReturn(new PageResponse<>(List.of(order(OrderStatus.PLANNED)), 0, 20, 1, 1));

        this.mockMvc.perform(get("/api/v1/orders").param("status", "PLANNED").with(as("PLANNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].customerName").value("IKEA Zwolle"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void plannerCanAskForXml() throws Exception
    {
        when(this.orderService.get(1, 7)).thenReturn(order(OrderStatus.PLANNED));

        this.mockMvc.perform(get("/api/v1/orders/7").with(as("PLANNER")).accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML));
    }

    @Test
    void createAnswers201WithLocation() throws Exception
    {
        when(this.orderService.create(eq(1), any())).thenReturn(order(OrderStatus.PLANNED));

        this.mockMvc.perform(post("/api/v1/orders").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ORDER))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/orders/7"))
                .andExpect(jsonPath("$.status").value("PLANNED"));
    }

    @Test
    void anIncompleteOrderIs400WithFieldErrors() throws Exception
    {
        this.mockMvc.perform(post("/api/v1/orders").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"customerName\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());

        verify(this.orderService, never()).create(anyInt(), any());
    }

    @Test
    void anOrderOfAnotherCompanyIs404() throws Exception
    {
        when(this.orderService.get(1, 99)).thenThrow(new NotFoundException("Order 99 not found"));

        this.mockMvc.perform(get("/api/v1/orders/99").with(as("PLANNER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order 99 not found"));
    }

    @Test
    void refrigeratedOnANormalVehicleIs409WithTheReason() throws Exception
    {
        when(this.orderService.assign(1, 7, new AssignmentRequest(3, 5))).thenThrow(new ConflictException(
                "Refrigerated goods need a refrigerated vehicle; NT-02-CD has no refrigeration"));

        this.mockMvc.perform(put("/api/v1/orders/7/assignment").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\": 3, \"driverId\": 5}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Refrigerated goods need a refrigerated vehicle; NT-02-CD has no refrigeration"));
    }

    @Test
    void cancelAnswers204() throws Exception
    {
        when(this.orderService.cancel(1, 7)).thenReturn(order(OrderStatus.CANCELLED));

        this.mockMvc.perform(delete("/api/v1/orders/7").with(as("PLANNER")))
                .andExpect(status().isNoContent());

        verify(this.orderService).cancel(1, 7);
    }
}