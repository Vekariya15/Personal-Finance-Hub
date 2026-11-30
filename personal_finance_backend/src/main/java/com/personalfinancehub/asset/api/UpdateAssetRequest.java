package com.personalfinancehub.asset.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpdateAssetRequest(
        UUID categoryId,
        @Size(min = 1, max = 200) String name,
        @Size(max = 12) String isin,
        @Size(max = 32) String exchange,
        @Size(max = 64) String country,
        @Size(max = 64) String network,
        @Min(0) @Max(8) Short quantityPrecision,
        Boolean active) {}
