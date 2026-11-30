package com.personalfinancehub.platform.api;

import com.personalfinancehub.platform.application.PlatformService;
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
@RequestMapping("/api/v1/platforms")
public class PlatformController {

    private final PlatformService platformService;

    public PlatformController(PlatformService platformService) {
        this.platformService = platformService;
    }

    @GetMapping
    public List<PlatformResponse> listPlatforms(@AuthenticationPrincipal AppUserDetails user) {
        return platformService.listByUser(user.getId()).stream()
                .map(PlatformResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformResponse createPlatform(
            @AuthenticationPrincipal AppUserDetails user,
            @Valid @RequestBody CreatePlatformRequest request) {
        return PlatformResponse.from(platformService.create(user.getId(), request));
    }

    @PatchMapping("/{platformId}")
    public PlatformResponse updatePlatform(
            @AuthenticationPrincipal AppUserDetails user,
            @PathVariable UUID platformId,
            @Valid @RequestBody UpdatePlatformRequest request) {
        return PlatformResponse.from(platformService.update(user.getId(), platformId, request));
    }

    @PostMapping("/defaults")
    public List<PlatformResponse> seedDefaultPlatforms(@AuthenticationPrincipal AppUserDetails user) {
        return platformService.seedDefaults(user.getId()).stream()
                .map(PlatformResponse::from)
                .toList();
    }
}
