package com.example.backend.schema;

import java.sql.Connection;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

/**
 * Applies {@code schema.sql} at startup, treating a database it cannot reach as a warning
 * rather than a failure.
 *
 * <p>
 * This exists instead of {@code spring.sql.init.mode=always}, which would look simpler
 * and would break the app. Boot's initializer is a singleton, so it runs during context
 * refresh, and {@code DatabasePopulatorUtils.execute} asks the datasource for a
 * connection inside its own try block and rewraps whatever comes out as an
 * {@code UncategorizedScriptException}. Nothing catches it, so with MySQL stopped the app
 * would refuse to start and {@code /api/health} would never exist to report
 * {@code database: down} -- which is the one thing it is for.
 *
 * <p>
 * Neither property that looks like a fix is one.
 * {@code spring.datasource.hikari.initialization-fail-timeout=-1} only stops Hikari
 * failing when the pool is built, and the initializer explicitly <em>asks</em> for a
 * connection afterwards. {@code spring.sql.init.continue-on-error} only reaches
 * {@code ResourceDatabasePopulator}, which decides what to do when an individual
 * statement fails -- and no statement ever ran.
 *
 * <p>
 * So {@code spring.sql.init.*} is left alone entirely. Its {@code mode} defaults to
 * {@code embedded} and MySQL is not embedded, so Boot ignores {@code schema.sql} by
 * itself and only this class applies it.
 *
 * <p>
 * Like the rest of the failure reporting in this app, the swallowed exception is
 * deliberate. Leave it alone: removing the catch is enough to make a stopped MySQL fatal
 * at startup.
 */
@Component
class SchemaInitializer implements InitializingBean {

	private static final Logger logger = LoggerFactory.getLogger(SchemaInitializer.class);

	private final DataSource dataSource;

	SchemaInitializer(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	@Override
	public void afterPropertiesSet() {
		try (Connection connection = this.dataSource.getConnection()) {
			ScriptUtils.executeSqlScript(connection, new ClassPathResource("schema.sql"));
			logger.info("Applied schema.sql");
		}
		catch (Exception ex) {
			logger.warn("Could not apply schema.sql, the database is unreachable: {}. "
					+ "Start MySQL with `mise run db` and restart the app.", ex.getMessage());
		}
	}

}
