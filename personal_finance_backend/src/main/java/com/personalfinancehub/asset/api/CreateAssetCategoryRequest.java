package com.personalfinancehub.asset.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAssetCategoryRequest(
        @NotBlank
        @Size(max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "Code may only contain letters, digits, and underscores")
        String code,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description) {}
