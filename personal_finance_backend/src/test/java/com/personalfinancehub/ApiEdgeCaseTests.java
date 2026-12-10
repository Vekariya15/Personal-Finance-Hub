package com.personalfinancehub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.personalfinancehub.dto.PeriodFinancialSummaryResponse;
import com.personalfinancehub.service.FinancialTransactionService;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Exercises empty datasets, null and invalid input through the HTTP API. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:financehub;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class ApiEdgeCaseTests {

    private static final String API = "/api/v1/financial-transactions";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private FinancialTransactionService transactionService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void emptyDatasetProducesZeroTotalsAndNoSavingsRate() {
        PeriodFinancialSummaryResponse allTime = transactionService.getPeriodSummary(null, null);
        assertThat(allTime.income()).isEqualTo("0.00");
        assertThat(allTime.savingsRate()).isNull();
        assertThat(allTime.monthCount()).isZero();
        assertThat(allTime.months()).isEmpty();

        PeriodFinancialSummaryResponse quarter = transactionService.getPeriodSummary(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        assertThat(quarter.monthCount()).isEqualTo(3);
        assertThat(quarter.months()).hasSize(3)
                .allMatch(month -> month.income().equals("0.00") && month.expense().equals("0.00"));
        assertThat(quarter.fullMonthCount()).isEqualTo(3);
        assertThat(quarter.averageMonthlyExpense()).isEqualTo("0.00");
    }

    @Test
    void analyticsOnAnEmptyDatabaseReturnNullRatiosInsteadOfFailing() throws Exception {
        mvc.perform(get("/api/v1/analytics/overview")
                        .param("fromDate", "2026-07-01").param("toDate", "2026-12-09"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comparison.incomeChangePercent").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.spending.essentialSharePercent").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.spending.largestExpense").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.spending.averageDailyExpense").value(0.0))
                .andExpect(jsonPath("$.monthlySavingsRates.length()").value(6))
                .andExpect(jsonPath("$.netWorth.totalInr").value(0.0))
                .andExpect(jsonPath("$.netWorth.emergencyFundMonths").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.investing.activePlans").value(0))
                .andExpect(jsonPath("$.investing.investmentRatePercent").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.movers.gainers").isEmpty())
                .andExpect(jsonPath("$.movers.largestPosition").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void analyticsRejectMissingOrReversedDates() throws Exception {
        mvc.perform(get("/api/v1/analytics/overview").param("fromDate", "2026-07-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/analytics/overview")
                        .param("fromDate", "2026-12-09").param("toDate", "2026-07-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/analytics/overview")
                        .param("fromDate", "not-a-date").param("toDate", "2026-07-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void negativeSavingsRateWhenSpendingExceedsIncome() throws Exception {
        create("INCOME", "SALARY", "1000.00");
        create("EXPENSE", "GROCERIES", "1500.00");
        PeriodFinancialSummaryResponse summary = transactionService.getPeriodSummary(null, null);
        assertThat(summary.netCashFlow()).isEqualTo("-500.00");
        assertThat(summary.savingsRate()).isEqualTo("-50.00");
        assertThat(summary.expenseCategories().get(0).sharePercent()).isEqualTo("100.00");
    }

    @Test
    void invalidQueriesReturnBadRequest() throws Exception {
        mvc.perform(get(API + "/summary/monthly").param("year", "2026").param("month", "13"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(API + "/summary/period")
                        .param("fromDate", "2026-12-01").param("toDate", "2026-01-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(API).param("fromDate", "2026-13-45")).andExpect(status().isBadRequest());
        mvc.perform(get(API).param("type", "LOAN")).andExpect(status().isBadRequest());
        mvc.perform(get(API + "/999999")).andExpect(status().isNotFound());
        mvc.perform(get(API + "/categories")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/investments/history").param("fromDate", "2026-01-01"))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"GROCERIES\",\"description\":\"x\",\"amount\":-5,\"transactionDate\":\"2026-12-01\"}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"GROCERIES\",\"description\":\"x\",\"amount\":0,\"transactionDate\":\"2026-12-01\"}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"GROCERIES\",\"description\":\"x\",\"amount\":1.005,\"transactionDate\":\"2026-12-01\"}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"SALARY\",\"description\":\"x\",\"amount\":5,\"transactionDate\":\"2026-12-01\"}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"GROCERIES\",\"description\":\"   \",\"amount\":5,\"transactionDate\":\"2026-12-01\"}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"GROCERIES\",\"description\":\"x\",\"amount\":5,\"transactionDate\":null}",
        "{\"transactionType\":\"EXPENSE\",\"category\":\"NOT_A_CATEGORY\",\"description\":\"x\",\"amount\":5,\"transactionDate\":\"2026-12-01\"}",
        "not json"
    })
    void invalidTransactionsAreRejected(String body) throws Exception {
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(transactionService.getTransactions(null, null, null, null)).isEmpty();
    }

    @Test
    void validTransactionRoundTripsThroughTheApi() throws Exception {
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content("""
                        {"transactionType":"INCOME","category":"FREELANCE","description":"  Logo design  ",
                         "amount":"12500.5","transactionDate":"2026-12-01","accountName":"  "}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("12500.50"))
                .andExpect(jsonPath("$.description").value("Logo design"))
                .andExpect(jsonPath("$.accountName").doesNotExist());
    }

    private void create(String type, String category, String amount) throws Exception {
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content("""
                        {"transactionType":"%s","category":"%s","description":"Test",
                         "amount":"%s","transactionDate":"2026-12-01"}
                        """.formatted(type, category, amount)))
                .andExpect(status().isCreated());
    }
}
