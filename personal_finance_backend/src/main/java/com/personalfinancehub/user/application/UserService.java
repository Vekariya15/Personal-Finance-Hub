package com.personalfinancehub.user.application;

import com.personalfinancehub.common.error.ConflictException;
import com.personalfinancehub.user.api.RegisterRequest;
import com.personalfinancehub.user.domain.UserAccount;
import com.personalfinancehub.user.domain.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ConflictException("An account with that email already exists");
        }
        UserAccount user = new UserAccount(email, passwordEncoder.encode(request.password()), request.displayName().trim());
        return users.save(user);
    }
}
