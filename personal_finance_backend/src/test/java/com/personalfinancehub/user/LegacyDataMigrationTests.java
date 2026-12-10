package com.personalfinancehub.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.personalfinancehub.user.entity.AppUser;
import com.personalfinancehub.user.service.UserRegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Upgrading a database created before sign-in existed: Hibernate's schema update adds
 * owner_id to tables that already hold rows, and the first user to register owns them.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:financehub-legacy;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=update",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:legacy-schema.sql"
})
class LegacyDataMigrationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UserRegistrationService registrationService;

    @Test
    void existingRowsSurviveTheUpgradeAndGoToTheFirstUser() {
        Long ownerBefore = jdbcTemplate.queryForObject(
                "SELECT owner_id FROM financial_transactions WHERE description = 'Legacy salary'",
                Long.class);
        assertThat(ownerBefore).isEqualTo(-1L);

        AppUser first = registrationService.register("owner", "Owner", "owner-password-1");
        AppUser second = registrationService.register("guest", "Guest", "guest-password-1");

        Long ownerAfter = jdbcTemplate.queryForObject(
                "SELECT owner_id FROM financial_transactions WHERE description = 'Legacy salary'",
                Long.class);
        assertThat(ownerAfter).isEqualTo(first.getId()).isNotEqualTo(second.getId());
    }
}
