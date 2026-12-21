package com.nhlstenden.fleetmaster.common.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

/** One place that reads who is calling from the JWT. Claim names match JwtService (accounts). */
public final class CurrentUser
{
    private CurrentUser()
    {
    }

    public static Integer companyId(Jwt jwt)
    {
        Number companyId = (jwt == null) ? null : jwt.getClaim("company_id");
        if (companyId == null)
        {
            throw new AccessDeniedException("The token has no company"); // → 403 via our handler
        }
        return companyId.intValue();
    }

    public static Integer userId(Jwt jwt)
    {
        Number userId = (jwt == null) ? null : jwt.getClaim("user_id");
        if (userId == null)
        {
            throw new AccessDeniedException("The token has no user"); // → 403 via our handler
        }
        return userId.intValue();
    }
}