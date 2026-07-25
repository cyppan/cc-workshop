package com.example.backend.health;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The single endpoint of the walking skeleton. It proves the whole vertical is
 * wired: the browser reaches Vite, Vite proxies to Spring, Spring reaches MySQL.
 */
@RestController
@RequestMapping("/api")
class HealthController {

	private final JdbcTemplate jdbc;

	HealthController(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@GetMapping("/health")
	Health health() {
		return new Health("backend", databaseStatus());
	}

	/**
	 * Reports the database as "down" rather than propagating the failure, so the
	 * app still answers when MySQL is not running and the UI can say why.
	 */
	private String databaseStatus() {
		try {
			this.jdbc.queryForObject("select 1", Integer.class);
			return "up";
		}
		catch (Exception ex) {
			return "down";
		}
	}

	record Health(String service, String database) {
	}

}
