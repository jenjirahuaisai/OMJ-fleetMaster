package com.nhlstenden.fleetmaster.billing.controller;

import com.nhlstenden.fleetmaster.billing.dto.ChangeLicenceRequest;
import com.nhlstenden.fleetmaster.billing.dto.LicenceLevelResponse;
import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;
import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The company's licence. Only the company administrator manages the licence (use case),
 * and the company always comes from the JWT, never from the request.
 */
@RestController
@RequestMapping(value = "/api/v1/licence",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Licence", description = "Billing: licence level, limits, trial and discount of the company")
public class LicenceController
{
    private static final String ADMIN = "hasRole('COMPANY_ADMIN')";

    private final LicenceService licenceService;

    public LicenceController(LicenceService licenceService)
    {
        this.licenceService = licenceService;
    }

    @GetMapping
    @PreAuthorize(ADMIN)
    @Operation(summary = "Get the company's current licence",
            description = "Level, monthly price, limits for vehicles / drivers / active orders, "
                    + "trial end date and a discount that is valid today.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The current licence"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator may see the licence"),
            @ApiResponse(responseCode = "404", description = "The company has no active licence (e.g. the trial has ended)")
    })
    public LicenceResponse getLicence(@AuthenticationPrincipal Jwt jwt)
    {
        return this.licenceService.getActiveLicence(CurrentUser.companyId(jwt));
    }

    @GetMapping("/levels")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Price list: all licence levels", description = "Cheapest first, with the limits of each level.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The levels"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator")
    })
    public List<LicenceLevelResponse> getLevels()
    {
        return this.licenceService.getLevels();
    }

    @PutMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(ADMIN)
    @Operation(summary = "Change the licence level (upgrade, downgrade or trial to paid)",
            description = "Ends the current licence today and starts a paid licence on the new level. "
                    + "A downgrade is refused while the company has more vehicles or drivers than the new level allows. "
                    + "If the company accepted an invitation, both companies get the invitation discount.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The new licence"),
            @ApiResponse(responseCode = "400", description = "levelCode missing or unknown"),
            @ApiResponse(responseCode = "401", description = "No token or an invalid token"),
            @ApiResponse(responseCode = "403", description = "Only the company administrator may change the licence"),
            @ApiResponse(responseCode = "409", description = "Already this level, or usage above the new level's limits")
    })
    public LicenceResponse changeLevel(@AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody ChangeLicenceRequest request)
    {
        return this.licenceService.changeLevel(CurrentUser.companyId(jwt), request.levelCode());
    }
}
