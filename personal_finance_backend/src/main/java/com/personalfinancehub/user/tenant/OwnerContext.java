package com.personalfinancehub.user.tenant;

import com.personalfinancehub.user.security.AppUserPrincipal;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Works out whose data the current thread may touch.
 *
 * <ol>
 *   <li>An explicit {@link #runAs(Long, Supplier)} block (startup seeding, account claiming).</li>
 *   <li>Otherwise the signed-in user from Spring Security.</li>
 *   <li>Otherwise {@link #SYSTEM}: background or test code with no user, which is not filtered.
 *       Web requests never get here because every page and API requires sign-in.</li>
 * </ol>
 */
public final class OwnerContext {

    /** Owner id used when no user is involved; Hibernate treats it as the unfiltered root. */
    public static final Long SYSTEM = 0L;

    /** Owner of rows created before sign-in existed, until the first user claims them. */
    public static final Long UNCLAIMED = -1L;

    private static final ThreadLocal<Long> OVERRIDE = new ThreadLocal<>();

    private OwnerContext() {
    }

    public static Optional<Long> currentUserId() {
        Long override = OVERRIDE.get();
        if (override != null) {
            return SYSTEM.equals(override) ? Optional.empty() : Optional.of(override);
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            return Optional.of(principal.getId());
        }
        return Optional.empty();
    }

    /** The owner id for Hibernate: the current user, or {@link #SYSTEM}. */
    public static Long currentOwnerId() {
        return currentUserId().orElse(SYSTEM);
    }

    /** Runs {@code work} on behalf of {@code ownerId}, e.g. to seed data for a user at startup. */
    public static <T> T runAs(Long ownerId, Supplier<T> work) {
        Long previous = OVERRIDE.get();
        OVERRIDE.set(ownerId);
        try {
            return work.get();
        } finally {
            if (previous == null) {
                OVERRIDE.remove();
            } else {
                OVERRIDE.set(previous);
            }
        }
    }

    public static void runAs(Long ownerId, Runnable work) {
        runAs(ownerId, () -> {
            work.run();
            return null;
        });
    }
}
