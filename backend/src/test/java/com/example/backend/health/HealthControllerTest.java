package com.example.backend.health;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	JdbcTemplate jdbc;

	@Test
	void reportsDatabaseUpWhenTheProbeQuerySucceeds() {
		given(this.jdbc.queryForObject("select 1", Integer.class)).willReturn(1);

		assertThat(this.mvc.get().uri("/api/health")).hasStatusOk()
			.bodyJson()
			.isEqualTo("""
					{"service":"backend","database":"up"}""");
	}

	@Test
	void reportsDatabaseDownWhenTheProbeQueryFails() {
		given(this.jdbc.queryForObject("select 1", Integer.class))
			.willThrow(new DataAccessResourceFailureException("MySQL is not running"));

		assertThat(this.mvc.get().uri("/api/health")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.database")
			.isEqualTo("down");
	}

}
