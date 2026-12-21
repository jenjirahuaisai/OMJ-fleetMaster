package com.nhlstenden.fleetmaster.order.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.security.CurrentUser;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.service.WarehouseOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Orders at the warehouse employee's own location. Company and user come from the JWT;
 * the warehouse from the user's account (user_account.location_id).
 */
@RestController
@RequestMapping(value = "/api/v1/warehouse/orders",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Warehouse orders", description = "Orders & routes: orders at my warehouse and registering loading")
public class WarehouseOrderController
{
    private static final String WAREHOUSE = "hasRole('WAREHOUSE')";

    private final WarehouseOrderService warehouseOrderService;

    public WarehouseOrderController(WarehouseOrderService warehouseOrderService)
    {
        this.warehouseOrderService = warehouseOrderService;
    }

    @GetMapping
    @PreAuthorize(WAREHOUSE)
    @Operation(summary = "Orders loaded at my warehouse (paged)",
            description = "Without ?status: the orders still to load (PLANNED and ASSIGNED), earliest pickup first.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "One page of orders"),
            @ApiResponse(responseCode = "400", description = "Unknown status or sort field"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only warehouse employees"),
            @ApiResponse(responseCode = "409", description = "My account is not linked to a warehouse")
    })
    public PageResponse<OrderResponse> list(@AuthenticationPrincipal Jwt jwt,
                                            @RequestParam(required = false) OrderStatus status,
                                            @PageableDefault(size = 20, sort = "plannedPickupAt") Pageable pageable)
    {
        return this.warehouseOrderService.list(CurrentUser.companyId(jwt), CurrentUser.userId(jwt), status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(WAREHOUSE)
    @Operation(summary = "One order at my warehouse, with its route")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The order"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only warehouse employees"),
            @ApiResponse(responseCode = "404", description = "No order with this id at my warehouse"),
            @ApiResponse(responseCode = "409", description = "My account is not linked to a warehouse")
    })
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        return this.warehouseOrderService.get(CurrentUser.companyId(jwt), CurrentUser.userId(jwt), id);
    }

    @PostMapping("/{id}/loading")
    @PreAuthorize(WAREHOUSE)
    @Operation(summary = "Register that the goods are loaded",
            description = "Only for an ASSIGNED order (vehicle known, not left yet), and only once.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Loading registered; the body is the updated order"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only warehouse employees"),
            @ApiResponse(responseCode = "404", description = "No order with this id at my warehouse"),
            @ApiResponse(responseCode = "409", description = "Already loaded, not ASSIGNED, or no warehouse linked")
    })
    public OrderResponse registerLoading(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        return this.warehouseOrderService.registerLoading(CurrentUser.companyId(jwt), CurrentUser.userId(jwt), id);
    }
}