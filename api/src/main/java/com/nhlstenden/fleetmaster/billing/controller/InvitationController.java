package com.nhlstenden.fleetmaster.billing.controller;

import java.net.URI;
import java.util.List;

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
import org.springframework.web.bind.annotation.RestController;

import com.nhlstenden.fleetmaster.billing.dto.InvitationRequest;
import com.nhlstenden.fleetmaster.billing.dto.InvitationResponse;
import com.nhlstenden.fleetmaster.billing.service.InvitationService;
import com.nhlstenden.fleetmaster.common.security.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Invitations between companies. Only the company administrator manages them; the company
 * comes from the JWT claim company_id and the administrator's email from the JWT subject.
 */
@RestController
@RequestMapping(value = "/api/v1/invitations",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Invitations", description = "Billing: invite another organisation; both companies get a discount "
        + "once the invited company activates a paid licence")
public class InvitationController
{
    private static final String ADMIN = "hasRole('COMPANY_ADMIN')";

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService)
    {
        this.invitationService = invitationService;
    }

    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(ADMIN)
    @Operation(summary = "Invite a new organisation by email",
            description = "The address must not have a FleetMaster account yet. Valid for 30 days. "
                    + "Each address can be invited only once by the same company.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Invitation sent"),
            @ApiResponse(responseCode = "400", description = "Email missing or invalid"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator may invite"),
            @ApiResponse(responseCode = "409", description = "Already invited, or the address already has an account")
    })
    public ResponseEntity<InvitationResponse> send(@AuthenticationPrincipal Jwt jwt,
                                                   @Valid @RequestBody InvitationRequest request)
    {
        InvitationResponse created = this.invitationService.send(CurrentUser.companyId(jwt), request.email());
        return ResponseEntity.created(URI.create("/api/v1/invitations/sent")).body(created);
    }

    @GetMapping("/sent")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Invitations my company has sent", description = "Newest first, with their current status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The list (can be empty)"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator")
    })
    public List<InvitationResponse> sent(@AuthenticationPrincipal Jwt jwt)
    {
        return this.invitationService.sent(CurrentUser.companyId(jwt));
    }

    @GetMapping("/received")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Invitations sent to my email address",
            description = "For a newly registered company: shows who invited you, so you can accept.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The list (can be empty)"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator")
    })
    public List<InvitationResponse> received(@AuthenticationPrincipal Jwt jwt)
    {
        return this.invitationService.received(jwt.getSubject());
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Accept an invitation sent to my email address",
            description = "Links my company to the invitation. The discount itself starts later, "
                    + "when my company activates a paid licence.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Accepted"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator"),
            @ApiResponse(responseCode = "404", description = "No invitation with this id for my email address"),
            @ApiResponse(responseCode = "409", description = "Expired, already accepted, or my company already accepted one")
    })
    public InvitationResponse accept(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        return this.invitationService.accept(id, CurrentUser.companyId(jwt), jwt.getSubject());
    }
}
