package com.nhlstenden.fleetmaster.order.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.security.CurrentUser;
import com.nhlstenden.fleetmaster.order.dto.AssignmentRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderRequest;
import com.nhlstenden.fleetmaster.order.dto.OrderResponse;
import com.nhlstenden.fleetmaster.order.entity.OrderStatus;
import com.nhlstenden.fleetmaster.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Transport orders for the planner. The company always comes from the JWT (claim company_id),
 * never from the request, so a planner only sees and changes his own company's orders.
 */
@RestController
@RequestMapping(value = "/api/v1/orders",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Transport orders", description = "Orders & routes: create, plan, assign and cancel transport orders")
public class OrderController
{
    private static final String PLANNER = "hasRole('PLANNER')";

    private final OrderService orderService;

    public OrderController(OrderService orderService)
    {
        this.orderService = orderService;
    }

    @GetMapping
    @PreAuthorize(PLANNER)
    @Operation(summary = "List the company's orders (paged, optional status filter)",
            description = "Newest pickup first by default. Use ?status=PLANNED and ?page=0&size=20&sort=plannedPickupAt,asc.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "One page of orders"),
            @ApiResponse(responseCode = "400", description = "Unknown status or sort field"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only planners manage orders")
    })
    public PageResponse<OrderResponse> list(@AuthenticationPrincipal Jwt jwt,
                                            @RequestParam(required = false) OrderStatus status,
                                            @PageableDefault(size = 20, sort = "plannedPickupAt",
                                                    direction = Sort.Direction.DESC) Pageable pageable)
    {
        return this.orderService.list(CurrentUser.companyId(jwt), status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(PLANNER)
    @Operation(summary = "Get one order with its recorded route")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The order"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only planners manage orders"),
            @ApiResponse(responseCode = "404", description = "No order with this id in your company")
    })
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        return this.orderService.get(CurrentUser.companyId(jwt), id);
    }

    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(PLANNER)
    @Operation(summary = "Create an order (status PLANNED)",
            description = "Checks the licence limit for active orders. Vehicle and driver are assigned afterwards.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created; Location header points to it"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid fields, delivery before pickup"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only planners manage orders"),
            @ApiResponse(responseCode = "409", description = "Licence limit for active orders reached")
    })
    public ResponseEntity<OrderResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                @Valid @RequestBody OrderRequest request)
    {
        OrderResponse created = this.orderService.create(CurrentUser.companyId(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping(value = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(PLANNER)
    @Operation(summary = "Change an order's details (only while PLANNED or ASSIGNED)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The changed order"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid fields"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only planners manage orders"),
            @ApiResponse(responseCode = "404", description = "No order with this id in your company"),
            @ApiResponse(responseCode = "409", description = "Order already on its way, completed or cancelled; "
                    + "or the new load no longer fits the assigned vehicle")
    })
    public OrderResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id,
                                @Valid @RequestBody OrderRequest request)
    {
        return this.orderService.update(CurrentUser.companyId(jwt), id, request);
    }

    @PutMapping(value = "/{id}/assignment", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(PLANNER)
    @Operation(summary = "Assign a vehicle and a driver (order becomes ASSIGNED)",
            description = "Refrigerated goods need a refrigerated vehicle; the vehicle must carry the load type "
                    + "and weight; the driver must be an active DRIVER of your company.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The assigned order"),
            @ApiResponse(responseCode = "400", description = "vehicleId or driverId missing or unknown"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only planners manage orders"),
            @ApiResponse(responseCode = "404", description = "No order with this id in your company"),
            @ApiResponse(responseCode = "409", description = "Vehicle not suitable or not available, "
                    + "user is not a driver, or the order can no longer be changed")
    })
    public OrderResponse assign(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id,
                                @Valid @RequestBody AssignmentRequest request)
    {
        return this.orderService.assign(CurrentUser.companyId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(PLANNER)
    @Operation(summary = "Cancel an order (only while PLANNED or ASSIGNED)",
            description = "Soft delete: the order is kept as history with status CANCELLED and no longer counts "
                    + "towards the licence limit.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Order cancelled"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only planners manage orders"),
            @ApiResponse(responseCode = "404", description = "No order with this id in your company"),
            @ApiResponse(responseCode = "409", description = "Order already on its way, completed or cancelled")
    })
    public ResponseEntity<Void> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        this.orderService.cancel(CurrentUser.companyId(jwt), id);
        return ResponseEntity.noContent().build();
    }
}