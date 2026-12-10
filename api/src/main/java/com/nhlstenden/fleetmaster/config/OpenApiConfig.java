package com.nhlstenden.fleetmaster.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Tells Swagger that the API uses JWT bearer tokens. This adds the "Authorize" button,
 * and Swagger then sends "Authorization: Bearer <token>" with every request.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "FleetMaster API", version = "v1",
                description = "Fleet, transport order and licence management. "
                        + "Log in with POST /api/v1/auth/login and paste the accessToken under Authorize."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig
{
}
