package com.personalfinancehub;

import static org.assertj.core.api.Assertions.assertThat;

import com.personalfinancehub.support.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"test", "prod"})
class ProdHibernateDdlGuardTest extends AbstractPostgresIT {

    @Autowired
    private Environment environment;

    @Test
    void productionProfileDoesNotLetHibernateMutateSchema() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("none");
    }
}
