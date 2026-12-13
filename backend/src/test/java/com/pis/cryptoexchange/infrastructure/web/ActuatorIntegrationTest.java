package com.pis.cryptoexchange.infrastructure.web;

import java.nio.charset.StandardCharsets;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.pis.cryptoexchange.TestClockConfiguration;
import com.pis.cryptoexchange.TestcontainersConfiguration;

@SpringBootTest(properties = {
		"binance.enabled=false",
		"management.prometheus.metrics.export.enabled=true"
})
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
@ExtendWith(SoftAssertionsExtension.class)
class ActuatorIntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Test
	void testActuatorHealth_whenUnauthenticated_shouldReturnUp(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/actuator/health").exchange();

		// then
		final var body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		softly.assertThat(body).contains("\"status\":\"UP\"");
	}

	@Test
	void testActuatorPrometheus_whenUnauthenticated_shouldExposeMetrics(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/actuator/prometheus").exchange();

		// then
		final var body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		softly.assertThat(body).contains("cryptoexchange_prices_sse_clients");
		softly.assertThat(body).contains("application=\"cryptoexchange\"");
	}

	@Test
	void testActuatorInfo_whenBuilt_shouldExposeBuildVersion(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/actuator/info").exchange();

		// then
		final var body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		softly.assertThat(body).containsPattern("\"version\":\"\\d+\\.\\d+\\.\\d+");
	}
}
