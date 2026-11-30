package com.personalfinancehub.currency.api;

import com.personalfinancehub.currency.application.FxRateService;
import com.personalfinancehub.security.AppUserDetails;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fx-rates")
public class FxRateController {

    private final FxRateService fxRateService;

    public FxRateController(FxRateService fxRateService) {
        this.fxRateService = fxRateService;
    }

    @GetMapping
    public List<FxRateResponse> listRates(@AuthenticationPrincipal AppUserDetails user) {
        return fxRateService.listByUser(user.getId()).stream()
                .map(FxRateResponse::from)
                .toList();
    }

    @PutMapping
    public FxRateResponse upsertRate(
            @AuthenticationPrincipal AppUserDetails user,
            @Valid @RequestBody UpsertFxRateRequest request) {
        return FxRateResponse.from(fxRateService.upsertManualRate(user.getId(), request));
    }
}
