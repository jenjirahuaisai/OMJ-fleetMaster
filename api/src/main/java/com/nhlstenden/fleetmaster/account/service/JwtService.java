package com.nhlstenden.fleetmaster.account.service;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.config.SecurityProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class JwtService
{
    private final JwtEncoder encoder;
    private final SecurityProperties properties;

    public JwtService(JwtEncoder encoder, SecurityProperties properties)
    {
        this.encoder = encoder;
        this.properties = properties;
    }

    public String createAccessToken(UserAccount user)
    {
        Instant issuedAt = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwtIssuer())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(properties.accessTokenMinutes(), ChronoUnit.MINUTES))
                .subject(user.getEmail())
                .claim("user_id", user.getId())
                .claim("company_id", user.getCompany().getId())
                .claim("roles", List.of(user.getRole().getCode()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
