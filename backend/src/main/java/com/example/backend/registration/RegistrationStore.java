package com.example.backend.registration;

import java.util.Objects;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;

/**
 * The only place that writes to the registrations table.
 *
 * <p>
 * It exists mainly so {@link RegistrationController} has one collaborator a test can
 * replace. {@code HealthController} injects {@code JdbcTemplate} directly because its
 * whole query is {@code select 1}; a thirteen-column insert is different, and mocking
 * {@code JdbcClient} itself would mean stubbing every link of its fluent chain just to
 * assert what was stored.
 */
@Component
class RegistrationStore {

	private final JdbcClient jdbc;

	RegistrationStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Inserts the registration and returns its generated id.
	 *
	 * <p>
	 * Lets {@code DuplicateKeyException} out on a second submission with the same RPPS
	 * number rather than checking first: one round trip, and the unique index arbitrates,
	 * so two concurrent requests cannot both succeed the way a check-then-insert would
	 * allow.
	 */
	long save(RegistrationForm form) {
		KeyHolder generatedKeys = new GeneratedKeyHolder();
		// The named parameters are the record's component names, because that is what
		// paramSource(Object) binds against -- so the SQL below is also the column
		// mapping.
		// created_at is left to the default in schema.sql.
		this.jdbc.sql("""
				insert into registrations (civility, last_name, first_name, email, phone, profession, rpps_number,
						practice_address, postal_code, city, siret_number, sector, gdpr_consent)
				values (:civility, :lastName, :firstName, :email, :phone, :profession, :rppsNumber,
						:practiceAddress, :postalCode, :city, :siretNumber, :sector, :gdprConsent)
				""").paramSource(form).update(generatedKeys);
		return Objects.requireNonNull(generatedKeys.getKey(), "the insert returned no generated id").longValue();
	}

}
