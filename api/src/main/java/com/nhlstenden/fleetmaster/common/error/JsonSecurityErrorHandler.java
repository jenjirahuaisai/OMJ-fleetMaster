package com.nhlstenden.fleetmaster.common.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * Security errors happen before any controller, so GlobalExceptionHandler never sees them.
 * This writes the same ApiError JSON for 401 (no/invalid token) and 403 (role not allowed).
 * Used in SecurityConfig: .exceptionHandling(ex -> ex.authenticationEntryPoint(h).accessDeniedHandler(h))
 */
@Component
public class JsonSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler
{
    private final ObjectMapper objectMapper;

    public JsonSecurityErrorHandler(ObjectMapper objectMapper)
    {
        this.objectMapper = objectMapper;
    }

    // 401: not logged in, or the token is missing / expired / invalid
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException ex) throws IOException
    {
        write(response, HttpStatus.UNAUTHORIZED, "Login required: the token is missing, expired or invalid", request);
    }

    // 403: logged in, but the role may not do this
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException
    {
        write(response, HttpStatus.FORBIDDEN, "You do not have permission to do this", request);
    }

    private void write(HttpServletResponse response, HttpStatus status, String message,
                       HttpServletRequest request) throws IOException
    {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
                ApiError.of(status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }
}