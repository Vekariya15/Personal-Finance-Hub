package com.personalfinancehub.common.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Brings PostgreSQL databases created by earlier versions of the application in line
 * with the current entity model.
 *
 * <p>Hibernate's {@code ddl-auto=update} adds missing columns but never relaxes
 * existing constraints, so databases created before cash accounts existed still
 * require {@code last_four_digits}, and older rows have no account type. Each
 * statement is idempotent and runs only on PostgreSQL.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LegacySchemaUpgrader implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(LegacySchemaUpgrader.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public LegacySchemaUpgrader(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!isPostgres()) {
            return;
        }
        if (tableExists("investment_accounts")) {
            // Account names are now unique per user (owner_id, platform_id, account_name),
            // so the old database-wide constraint would stop two users using the same name.
            jdbcTemplate.execute("ALTER TABLE investment_accounts "
                    + "DROP CONSTRAINT IF EXISTS uq_investment_account_platform_name");
        }
        if (!tableExists("bank_accounts")) {
            return;
        }
        jdbcTemplate.execute(
                "ALTER TABLE bank_accounts ALTER COLUMN last_four_digits DROP NOT NULL");
        int updated = jdbcTemplate.update(
                "UPDATE bank_accounts SET account_type = 'BANK' WHERE account_type IS NULL");
        if (updated > 0) {
            logger.info("Assigned account type BANK to {} legacy bank account(s)", updated);
        }
    }

    private boolean isPostgres() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName()
                    .toLowerCase(java.util.Locale.ROOT).contains("postgres");
        } catch (SQLException exception) {
            logger.warn("Could not detect the database type; skipping legacy schema upgrade", exception);
            return false;
        }
    }

    private boolean tableExists(String table) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            try (var tables = metaData.getTables(null, null, table, new String[] {"TABLE"})) {
                return tables.next();
            }
        } catch (SQLException exception) {
            return false;
        }
    }
}
