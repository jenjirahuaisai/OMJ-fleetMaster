package com.nhlstenden.fleetmaster.order.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.security.CurrentUser;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.dto.RouteStopRequest;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.service.DriverOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * The driver's own orders and route. The driver comes from the JWT (claim user_id),
 * never from the request: a driver only ever sees the orders assigned to him.
 */
@RestController
@RequestMapping(value = "/api/v1/my-orders",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "My orders (driver)", description = "Orders & routes: the driver's orders and recording the route")
public class DriverOrderController
{
    private static final String DRIVER = "hasRole('DRIVER')";

    private final DriverOrderService driverOrderService;

    public DriverOrderController(DriverOrderService driverOrderService)
    {
        this.driverOrderService = driverOrderService;
    }

    @GetMapping
    @PreAuthorize(DRIVER)
    @Operation(summary = "My orders (paged)",
            description = "Without ?status: the orders still to drive (ASSIGNED and IN_TRANSIT), earliest pickup first.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "One page of my orders"),
            @ApiResponse(responseCode = "400", description = "Unknown status or sort field"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only drivers have their own orders")
    })
    public PageResponse<OrderResponse> list(@AuthenticationPrincipal Jwt jwt,
                                            @RequestParam(required = false) OrderStatus status,
                                            @PageableDefault(size = 20, sort = "plannedPickupAt") Pageable pageable)
    {
        return this.driverOrderService.list(CurrentUser.userId(jwt), status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(DRIVER)
    @Operation(summary = "One of my orders, with the route recorded so far")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The order"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only drivers have their own orders"),
            @ApiResponse(responseCode = "404", description = "No order with this id is assigned to me")
    })
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        return this.driverOrderService.get(CurrentUser.userId(jwt), id);
    }

    @PostMapping(value = "/{id}/stops", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(DRIVER)
    @Operation(summary = "Record departure, stopover or arrival",
            description = "Order: DEPARTURE once (order becomes IN_TRANSIT), any number of STOPOVERs, ARRIVAL once "
                    + "(order becomes COMPLETED automatically, by a database trigger). Returns the updated order.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Recorded; the body is the order with its new status"),
            @ApiResponse(responseCode = "400", description = "type missing or unknown, invalid address or note"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only drivers record a route"),
            @ApiResponse(responseCode = "404", description = "No order with this id is assigned to me"),
            @ApiResponse(responseCode = "409", description = "Wrong moment: e.g. arrival before departure, "
                    + "or a stop on a completed order")
    })
    public ResponseEntity<OrderResponse> recordStop(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id,
                                                    @Valid @RequestBody RouteStopRequest request)
    {
        OrderResponse order = this.driverOrderService.recordStop(CurrentUser.userId(jwt), id, request);
        return ResponseEntity.created(URI.create("/api/v1/my-orders/" + id)).body(order);
    }
}