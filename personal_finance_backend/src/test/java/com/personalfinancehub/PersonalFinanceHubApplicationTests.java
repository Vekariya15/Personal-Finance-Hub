package com.personalfinancehub;

import com.personalfinancehub.service.FinancialTransactionService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies application startup and basic transaction service behavior.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:financehub;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop"
})
class PersonalFinanceHubApplicationTests {

	@Autowired
	private FinancialTransactionService transactionService;

	/**
	 * Confirms that the Spring application context starts successfully.
	 */
	@Test
	void contextLoads() {
	}

	/**
	 * Confirms that unfiltered transaction searches work with all optional
	 * criteria absent.
	 */
	@Test
	void getTransactionsWithoutFiltersReturnsEmptyList() {
		assertThat(transactionService.getTransactions(null, null, null, null))
				.isEmpty();
	}

	/**
	 * Confirms that the finance stylesheet is included in the application
	 * classpath for static serving.
	 */
	@Test
	void financeStylesheetIsAvailable() {
		assertThat(new ClassPathResource("static/css/finance.css").exists())
				.isTrue();
	}

}
