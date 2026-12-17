package com.nhlstenden.fleetmaster.account.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "companyName is required")
        @Size(max = 100, message = "companyName must be at most 100 characters")
        String companyName,

        @NotBlank(message = "administratorName is required")
        @Size(max = 100, message = "administratorName must be at most 100 characters")
        String administratorName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 255, message = "email must be at most 255 characters")
        String email,

        @NotBlank(message = "password is required")
        @Size(min = 12, max = 72, message = "password must be 12 to 72 characters")
        String password) {
}