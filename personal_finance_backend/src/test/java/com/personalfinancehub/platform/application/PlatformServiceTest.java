package com.personalfinancehub.platform.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.personalfinancehub.common.error.ConflictException;
import com.personalfinancehub.platform.api.CreatePlatformRequest;
import com.personalfinancehub.platform.domain.Platform;
import com.personalfinancehub.platform.domain.PlatformKind;
import com.personalfinancehub.platform.domain.PlatformRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlatformServiceTest {

    @Mock
    private PlatformRepository platformRepository;

    private PlatformService platformService;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        platformService = new PlatformService(platformRepository);
    }

    @Test
    void createNormalizesCodeAndRejectsDuplicates() {
        when(platformRepository.existsByUserIdAndCode(userId, "ZERODHA")).thenReturn(false);
        when(platformRepository.save(any(Platform.class))).thenAnswer(inv -> inv.getArgument(0));

        Platform created = platformService.create(
                userId, new CreatePlatformRequest(" zerodha ", "Zerodha Kite", PlatformKind.BROKER, true, true, false));
        assertThat(created.getCode()).isEqualTo("ZERODHA");

        when(platformRepository.existsByUserIdAndCode(userId, "ZERODHA")).thenReturn(true);
        assertThatThrownBy(() -> platformService.create(
                        userId, new CreatePlatformRequest("zerodha", "Zerodha", PlatformKind.BROKER, true, true, false)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void seedDefaultsSkipsExistingCodes() {
        when(platformRepository.existsByUserIdAndCode(any(), any())).thenReturn(false);
        when(platformRepository.existsByUserIdAndCode(userId, "ZERODHA")).thenReturn(true);
        when(platformRepository.findAllByUserIdOrderByNameAsc(userId)).thenReturn(List.of());

        platformService.seedDefaults(userId);

        verify(platformRepository, times(4)).save(any(Platform.class));
    }
}
