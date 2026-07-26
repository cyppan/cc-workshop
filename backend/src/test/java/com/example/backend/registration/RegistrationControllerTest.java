package com.example.backend.registration;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Covers the HTTP half: status codes, the shared error body, and that the form is
 * normalised before it is stored. The rules themselves live in
 * {@link RegistrationValidatorTest}.
 *
 * <p>
 * {@code @WebMvcTest} only loads the named controller, so {@code RegistrationStore} is
 * mocked and no datasource is ever needed -- which is what keeps {@code mise run verify}
 * free of Docker.
 */
@WebMvcTest(RegistrationController.class)
class RegistrationControllerTest {

	/**
	 * Jackson 3, so the package root is tools.jackson and the mapper is built, not
	 * new-ed.
	 */
	private static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	RegistrationStore store;

	@Test
	void storesTheRegistrationAndAnswersCreated() {
		given(this.store.save(any())).willReturn(42L);

		assertThat(post(validBody())).hasStatus(HttpStatus.CREATED).bodyJson().isEqualTo("""
				{"id":42}""");
	}

	@Test
	void normalisesTheFormBeforeStoringIt() {
		given(this.store.save(any())).willReturn(1L);
		Map<String, Object> body = validBody();
		body.put("lastName", "  Dupont  ");
		body.put("email", "Claire.Dupont@Example.FR");
		body.put("phone", "+33 1 23 45 67 89");
		body.put("rppsNumber", "12 345 678 901");
		body.put("postalCode", "01 000");

		assertThat(post(body)).hasStatus(HttpStatus.CREATED);

		ArgumentCaptor<RegistrationForm> stored = ArgumentCaptor.forClass(RegistrationForm.class);
		then(this.store).should().save(stored.capture());
		assertThat(stored.getValue().lastName()).isEqualTo("Dupont");
		assertThat(stored.getValue().email()).isEqualTo("claire.dupont@example.fr");
		assertThat(stored.getValue().phone()).isEqualTo("0123456789");
		assertThat(stored.getValue().rppsNumber()).isEqualTo("12345678901");
		assertThat(stored.getValue().postalCode()).isEqualTo("01000");
	}

	@Test
	void rejectsAnEmptyFormWithOneErrorPerFieldAndStoresNothing() {
		assertThat(this.mvc.post().uri("/api/registrations").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors")
			.asArray()
			.hasSize(13);

		then(this.store).shouldHaveNoInteractions();
	}

	@Test
	void answersBadRequestWithTheFieldTheFormHasToFix() {
		Map<String, Object> body = validBody();
		body.put("rppsNumber", "123");

		assertThat(post(body)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().isEqualTo("""
				{"errors":[{"field":"rppsNumber","message":"Le numéro RPPS doit comporter 11 chiffres."}]}""");
	}

	@Test
	void answersBadRequestWhenConsentWasNotGiven() {
		Map<String, Object> body = validBody();
		body.put("gdprConsent", false);

		assertThat(post(body)).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors[0].field")
			.isEqualTo("gdprConsent");
	}

	@Test
	void answersConflictWhenTheRppsNumberIsAlreadyRegistered() {
		given(this.store.save(any()))
			.willThrow(new DuplicateKeyException("Duplicate entry for key uk_registrations_rpps_number"));

		assertThat(post(validBody())).hasStatus(HttpStatus.CONFLICT).bodyJson().isEqualTo("""
				{"errors":[{"field":"rppsNumber","message":"Ce numéro RPPS est déjà inscrit."}]}""");
	}

	/**
	 * The counterpart of {@code /api/health} reporting {@code database: down}: with MySQL
	 * stopped the form says so in French rather than surfacing a stack trace. The error
	 * is not attributable to one input, so its field is null and the form shows a banner.
	 */
	@Test
	void answersServiceUnavailableWhenTheDatabaseIsDown() {
		given(this.store.save(any())).willThrow(new DataAccessResourceFailureException("MySQL is not running"));

		assertThat(post(validBody())).hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
			.bodyJson()
			.extractingPath("$.errors[0].field")
			.isNull();
	}

	private MockMvcTester.MockMvcRequestBuilder post(Map<String, Object> body) {
		return this.mvc.post()
			.uri("/api/registrations")
			.contentType(MediaType.APPLICATION_JSON)
			.content(JSON.writeValueAsString(body));
	}

	/**
	 * Mutable and rebuilt per test, so each test only says which field it changes. A map
	 * rather than a text block keeps gdprConsent a real boolean instead of a quoted
	 * string.
	 */
	private static Map<String, Object> validBody() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("civility", "docteur");
		body.put("lastName", "Dupont");
		body.put("firstName", "Claire");
		body.put("email", "claire.dupont@example.fr");
		body.put("phone", "01 23 45 67 89");
		body.put("profession", "medecin");
		body.put("rppsNumber", "12345678901");
		body.put("practiceAddress", "12 rue des Lilas");
		body.put("postalCode", "75008");
		body.put("city", "Paris");
		body.put("siretNumber", "12345678901234");
		body.put("sector", "secteur-1");
		body.put("gdprConsent", true);
		return body;
	}

}
