package com.personalfinancehub.asset.api;

import com.personalfinancehub.asset.application.AssetService;
import com.personalfinancehub.security.AppUserDetails;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/asset-categories")
public class AssetCategoryController {

    private final AssetService assetService;

    public AssetCategoryController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public List<AssetCategoryResponse> listCategories(@AuthenticationPrincipal AppUserDetails user) {
        return assetService.listCategories(user.getId()).stream()
                .map(AssetCategoryResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssetCategoryResponse createCategory(
            @AuthenticationPrincipal AppUserDetails user,
            @Valid @RequestBody CreateAssetCategoryRequest request) {
        return AssetCategoryResponse.from(assetService.createCategory(user.getId(), request));
    }
}
