package com.personalfinancehub.asset.api;

import com.personalfinancehub.asset.application.AssetService;
import com.personalfinancehub.security.AppUserDetails;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public List<AssetResponse> listAssets(@AuthenticationPrincipal AppUserDetails user) {
        return assetService.listAssets(user.getId()).stream()
                .map(AssetResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssetResponse createAsset(
            @AuthenticationPrincipal AppUserDetails user,
            @Valid @RequestBody CreateAssetRequest request) {
        return AssetResponse.from(assetService.createAsset(user.getId(), request));
    }

    @PatchMapping("/{assetId}")
    public AssetResponse updateAsset(
            @AuthenticationPrincipal AppUserDetails user,
            @PathVariable UUID assetId,
            @Valid @RequestBody UpdateAssetRequest request) {
        return AssetResponse.from(assetService.updateAsset(user.getId(), assetId, request));
    }
}
