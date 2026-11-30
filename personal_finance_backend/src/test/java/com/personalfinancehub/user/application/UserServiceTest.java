package com.personalfinancehub.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.personalfinancehub.common.error.ConflictException;
import com.personalfinancehub.user.api.RegisterRequest;
import com.personalfinancehub.user.domain.UserAccount;
import com.personalfinancehub.user.domain.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userAccountRepository, passwordEncoder);
    }

    @Test
    void registerNormalizesEmailAndHashesPassword() {
        when(userAccountRepository.existsByEmail("owner@example.com")).thenReturn(false);
        when(passwordEncoder.encode("correct-horse-battery")).thenReturn("$2a$12$hashed");
        when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        UserAccount saved = userService.register(
                new RegisterRequest("  OWNER@Example.COM ", "correct-horse-battery", "  Owner  "));

        assertThat(saved.getEmail()).isEqualTo("owner@example.com");
        assertThat(saved.getDisplayName()).isEqualTo("Owner");
        assertThat(saved.getPasswordHash()).isEqualTo("$2a$12$hashed");
        verify(userAccountRepository).save(any(UserAccount.class));
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() {
        when(userAccountRepository.existsByEmail("owner@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(
                        new RegisterRequest("owner@example.com", "correct-horse-battery", "Owner")))
                .isInstanceOf(ConflictException.class);
    }
}
