package com.personalfinancehub.account.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateAccountRequest(
        @NotNull UUID platformId,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3,8}$", message = "Currency must be 3-8 letters") String nativeCurrency,
        boolean historyIncomplete,
        @Size(max = 1000) String notes) {}
