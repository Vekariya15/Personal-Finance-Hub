package com.personalfinancehub.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.personalfinancehub.demo.DemoDataSeeder;
import com.personalfinancehub.user.entity.AppUser;
import com.personalfinancehub.user.repository.AppUserRepository;
import com.personalfinancehub.user.security.AppUserPrincipal;
import com.personalfinancehub.user.service.UserRegistrationService;
import com.personalfinancehub.user.tenant.OwnerContext;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Sign-in is required, every user sees only their own records, and the first user
 * inherits records created before accounts existed.
 *
 * <p>Not {@code @Transactional}: each request must open its own Hibernate session for
 * the signed-in user, as in production.</p>
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:financehub-isolation;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UserIsolationTests {

    private static final String TRANSACTIONS = "/api/v1/financial-transactions";
    private static final String HOLDINGS = "/api/v1/investments/holdings";
    private static final String PASSWORD = "test-password-1";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private DemoDataSeeder seeder;
    @Autowired
    private UserRegistrationService registrationService;
    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mvc;
    private AppUserPrincipal alice;
    private AppUserPrincipal bob;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        if (userRepository.count() == 0) {
            // Data written before sign-in existed is unclaimed (owner -1).
            OwnerContext.runAs(OwnerContext.SYSTEM, () -> seeder.seed(LocalDate.of(2026, 12, 10)));
            for (String table : List.of(
                    "financial_transactions", "bank_accounts", "bank_ledger_entries",
                    "investment_accounts", "investment_holding_snapshots", "investment_holdings",
                    "investment_sip_plans", "investment_stock_transactions")) {
                jdbcTemplate.update("UPDATE " + table + " SET owner_id = -1");
            }
            registrationService.register("Alice", "Alice", PASSWORD);
            registrationService.register("bob", "Bob", PASSWORD);
        }
        alice = principal("alice");
        bob = principal("bob");
    }

    @Test
    void firstUserClaimsExistingRecordsAndLaterUsersStartEmpty() throws Exception {
        Integer unowned = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM financial_transactions WHERE owner_id = -1", Integer.class);
        assertThat(unowned).isZero();

        mvc.perform(get(HOLDINGS).with(user(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.positionCount").value(org.hamcrest.Matchers.greaterThan(0)));
        mvc.perform(get(HOLDINGS).with(user(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.positionCount").value(0));
        mvc.perform(get("/api/v1/bank-accounts").with(user(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void usersCannotReadOrDeleteEachOthersRecords() throws Exception {
        String aliceList = mvc.perform(get(TRANSACTIONS).with(user(alice)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number aliceTransactionId = JsonPath.read(aliceList, "$[0].id");

        mvc.perform(get(TRANSACTIONS + "/" + aliceTransactionId).with(user(bob)))
                .andExpect(status().isNotFound());
        mvc.perform(delete(TRANSACTIONS + "/" + aliceTransactionId).with(user(bob)).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get(TRANSACTIONS + "/" + aliceTransactionId).with(user(alice)))
                .andExpect(status().isOk());
    }

    @Test
    void newRecordsBelongToTheirCreator() throws Exception {
        String created = mvc.perform(post(TRANSACTIONS).with(user(bob)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionType":"INCOME","category":"FREELANCE","description":"Bob's gig",
                                 "amount":"900","transactionDate":"2026-12-01"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.id");

        Long owner = jdbcTemplate.queryForObject(
                "SELECT owner_id FROM financial_transactions WHERE id = ?", Long.class, id.longValue());
        assertThat(owner).isEqualTo(bob.getId());
        mvc.perform(get(TRANSACTIONS + "/" + id).with(user(alice)))
                .andExpect(status().isNotFound());
    }

    @Test
    void signInIsRequiredAndWritesNeedCsrf() throws Exception {
        mvc.perform(get(TRANSACTIONS)).andExpect(status().isUnauthorized());
        mvc.perform(get("/overview")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(post(TRANSACTIONS).with(user(bob))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationRejectsDuplicateAndWeakInput() {
        assertThat(org.assertj.core.api.Assertions.catchThrowable(
                () -> registrationService.register("ALICE", null, PASSWORD)))
                .hasMessageContaining("already taken");
        assertThat(org.assertj.core.api.Assertions.catchThrowable(
                () -> registrationService.register("carol", null, "short")))
                .hasMessageContaining("at least 8");
        AppUser stored = userRepository.findByUsername("alice").orElseThrow();
        assertThat(stored.getPasswordHash()).startsWith("{bcrypt}").doesNotContain(PASSWORD);
    }

    private AppUserPrincipal principal(String username) {
        return AppUserPrincipal.from(userRepository.findByUsername(username).orElseThrow());
    }
}
