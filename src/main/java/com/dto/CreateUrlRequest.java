package com.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

import java.time.Instant;

public record CreateUrlRequest(

    @NotBlank(message = "URL is required")
    @URL(protocol = "https", message = "URL must be a valid HTTPS URL")
    @Size(max = 2048, message = "URL must not exceed 2048 characters")
    String originalUrl,

    @Pattern(
        regexp = "^[a-zA-Z0-9_-]{3,50}$",
        message = "Custom alias must be 3-50 characters and contain only letters, numbers, hyphens or underscores"
    )
    String customAlias,

    @Future(message = "Expiration date must be in the future")
    Instant expiresAt

) {}