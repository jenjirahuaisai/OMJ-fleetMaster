package com.nhlstenden.fleetmaster.common.error;

import com.nhlstenden.fleetmaster.account.exception.AccountException;
import com.nhlstenden.fleetmaster.common.exception.BadRequestException;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One place that turns every error into the shared ApiError format (JSON or XML).
 * Services throw NotFound/Conflict/BadRequestException; this class picks the status code.
 */
@RestControllerAdvice
public class GlobalExceptionHandler
{
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ---- 400: input ----

    // @Valid failed on a request body: list every wrong field
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request)
    {
        List<FieldErrorResponse> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldErrorResponse(fe.getField(), fe.getDefaultMessage()))
                .toList();
        String message = fieldErrors.stream()
                .map(FieldErrorResponse::message)
                .collect(Collectors.joining("; "));

        ApiError body = new ApiError(Instant.now(), 400, "Bad Request", message,
                request.getRequestURI(), fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    // Body is not valid JSON/XML, or a field has the wrong type / unknown enum value
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request)
    {
        return build(HttpStatus.BAD_REQUEST,
                "Request body is missing or invalid (check the syntax, field types and allowed values)", request);
    }

    // Wrong type in the URL, e.g. /vehicles/abc
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request)
    {
        return build(HttpStatus.BAD_REQUEST, "Parameter '" + ex.getName() + "' has an invalid value", request);
    }

    // ?sort=… with a field that does not exist
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiError> handleBadSort(PropertyReferenceException ex, HttpServletRequest request)
    {
        return build(HttpStatus.BAD_REQUEST, "Unknown sort field '" + ex.getPropertyName() + "'", request);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequest(BadRequestException ex, HttpServletRequest request)
    {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    // Accounts (login, register, verify): the exception carries its own status (401, 403, 409, 423, …)
    @ExceptionHandler(AccountException.class)
    public ResponseEntity<ApiError> handleAccount(AccountException ex, HttpServletRequest request)
    {
        return build(ex.getStatus(), ex.getMessage(), request);
    }

    // ---- 403 / 404 / 405 / 409 / 415 ----

    // Logged in, but the role is not allowed (@PreAuthorize)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request)
    {
        return build(HttpStatus.FORBIDDEN, "You do not have permission to do this", request);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NotFoundException ex, HttpServletRequest request)
    {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    // URL that does not exist
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoEndpoint(NoResourceFoundException ex, HttpServletRequest request)
    {
        return build(HttpStatus.NOT_FOUND, "Endpoint not found", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest request)
    {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Method " + ex.getMethod() + " is not allowed here", request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(ConflictException ex, HttpServletRequest request)
    {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    // Safety net: a database constraint (UNIQUE, FK, CHECK) refused the change
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request)
    {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT, "The request conflicts with existing data", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request)
    {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Content-Type not supported, use application/json or application/xml", request);
    }

    // ---- 500: anything else, without internal details ----

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request)
    {
        log.error("Unexpected error on {}", request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, HttpServletRequest request)
    {
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }
}