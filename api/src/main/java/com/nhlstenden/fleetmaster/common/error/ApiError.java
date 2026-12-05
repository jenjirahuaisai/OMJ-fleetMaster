package com.nhlstenden.fleetmaster.common.error;

import java.time.Instant;
import java.util.List;

public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldErrorResponse> fieldErrors
)
{
    public static ApiError of(int status, String error, String message, String path)
    {
        return new ApiError(Instant.now(), status, error, message, path, List.of());
    }
}