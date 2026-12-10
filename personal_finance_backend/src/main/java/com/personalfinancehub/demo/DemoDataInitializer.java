package com.personalfinancehub.demo;

import com.personalfinancehub.user.entity.AppUser;
import com.personalfinancehub.user.repository.AppUserRepository;
import com.personalfinancehub.user.service.UserRegistrationService;
import com.personalfinancehub.user.tenant.OwnerContext;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Seeds the demo dataset when the application starts with the {@code demo} profile.
 *
 * <p>The data is owned by a demo user (credentials in application-demo.yml), so signing in
 * as that user shows it, while any account registered afterwards starts empty. It never
 * writes to a database that already holds transactions, bank or investment accounts.</p>
 */
@Component
@Profile("demo")
public class DemoDataInitializer {

    private static final Logger logger = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final DemoDataSeeder seeder;
    private final AppUserRepository userRepository;
    private final UserRegistrationService registrationService;
    private final String demoUsername;
    private final String demoPassword;

    public DemoDataInitializer(
            DemoDataSeeder seeder,
            AppUserRepository userRepository,
            UserRegistrationService registrationService,
            @Value("${demo.user.username:demo}") String demoUsername,
            @Value("${demo.user.password}") String demoPassword) {
        this.seeder = seeder;
        this.userRepository = userRepository;
        this.registrationService = registrationService;
        this.demoUsername = UserRegistrationService.normalizeUsername(demoUsername);
        this.demoPassword = demoPassword;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void seedDemoData() {
        if (!seeder.isDatabaseEmpty()) {
            logger.info("Demo profile active but the database already has data; skipping demo seed");
            return;
        }
        AppUser demoUser = userRepository.findByUsername(demoUsername)
                .orElseGet(() -> registrationService.register(demoUsername, "Demo User", demoPassword));
        OwnerContext.runAs(demoUser.getId(), () -> seeder.seed(LocalDate.now()));
        logger.info("Seeded demo data for user '{}' relative to {}", demoUsername, LocalDate.now());
    }
}
