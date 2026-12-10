package com.personalfinancehub.user.service;

import com.personalfinancehub.user.entity.AppUser;
import com.personalfinancehub.user.repository.AppUserRepository;
import com.personalfinancehub.user.tenant.OwnerContext;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates accounts. The very first account also takes ownership of records created before
 * sign-in existed (owner -1, or no owner), so an existing single-user database keeps its data.
 */
@Service
public class UserRegistrationService {

    private static final Logger logger = LoggerFactory.getLogger(UserRegistrationService.class);

    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,40}");
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72; // BCrypt ignores bytes past 72.

    /** Tables whose rows belong to a user; kept in step with the entities carrying {@code @TenantId}. */
    static final List<String> OWNED_TABLES = List.of(
            "financial_transactions",
            "bank_accounts",
            "bank_ledger_entries",
            "investment_accounts",
            "investment_holding_snapshots",
            "investment_holdings",
            "investment_holding_imports",
            "investment_holding_import_rows",
            "investment_sip_plans",
            "investment_stock_transactions");

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public UserRegistrationService(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    public static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * @throws IllegalArgumentException with a user-facing message when input is invalid or taken
     */
    @Transactional
    public synchronized AppUser register(String username, String displayName, String password) {
        String normalized = normalizeUsername(username);
        if (!USERNAME.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Username must be 3–40 characters: letters, numbers, dot, dash or underscore.");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Password must be at most " + MAX_PASSWORD_LENGTH + " characters.");
        }
        if (userRepository.existsByUsername(normalized)) {
            throw new IllegalArgumentException("That username is already taken.");
        }
        String name = displayName == null || displayName.isBlank()
                ? normalized
                : displayName.trim();
        if (name.length() > 80) {
            throw new IllegalArgumentException("Display name must be at most 80 characters.");
        }
        boolean firstUser = userRepository.count() == 0;
        AppUser user = userRepository.saveAndFlush(
                new AppUser(normalized, name, passwordEncoder.encode(password)));
        if (firstUser) {
            claimUnownedRecords(user.getId());
        }
        return user;
    }

    private void claimUnownedRecords(Long ownerId) {
        int total = 0;
        for (String table : OWNED_TABLES) {
            // Table names come from the fixed list above, never from input.
            total += jdbcTemplate.update(
                    "UPDATE " + table + " SET owner_id = ? WHERE owner_id = ? OR owner_id IS NULL",
                    ownerId, OwnerContext.UNCLAIMED);
        }
        if (total > 0) {
            logger.info("First user {} took ownership of {} existing record(s)", ownerId, total);
        }
    }
}
