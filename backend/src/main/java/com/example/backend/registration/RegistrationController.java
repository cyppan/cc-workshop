package com.example.backend.registration;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registration of a French liberal practitioner (<i>praticien libéral</i>).
 *
 * <p>
 * Four outcomes, and none of them needs a {@code ResponseEntity}: the happy path is a
 * record plus {@code @ResponseStatus}, exactly like {@code HealthController}, and the
 * three failures are records returned from {@code @ExceptionHandler} methods. All three
 * failures share one body shape, {@code {"errors":[{"field":...,"message":...}]}}, so the
 * form has a single way to render whatever comes back.
 *
 * <p>
 * The handlers are local to this controller rather than a {@code @ControllerAdvice},
 * because the repo is organised per feature and there is nothing global to advise yet.
 */
@RestController
@RequestMapping("/api")
class RegistrationController {

	private static final Logger logger = LoggerFactory.getLogger(RegistrationController.class);

	private final RegistrationStore store;

	RegistrationController(RegistrationStore store) {
		this.store = store;
	}

	@PostMapping("/registrations")
	@ResponseStatus(HttpStatus.CREATED)
	Created register(@RequestBody RegistrationForm body) {
		RegistrationForm form = body.normalized();
		List<FieldError> errors = RegistrationValidator.validate(form);
		if (!errors.isEmpty()) {
			throw new InvalidRegistrationException(errors);
		}
		return new Created(this.store.save(form));
	}

	@ExceptionHandler(InvalidRegistrationException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	Errors onInvalidRegistration(InvalidRegistrationException ex) {
		return new Errors(ex.errors());
	}

	/**
	 * A second submission with the same RPPS number. 409 rather than 400 -- the body is
	 * well-formed, it just lost to an earlier one -- but the payload is still a field
	 * error, so the form shows it under the RPPS input like any other.
	 */
	@ExceptionHandler(DuplicateKeyException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	Errors onDuplicateRegistration(DuplicateKeyException ex) {
		return new Errors(List.of(new FieldError("rppsNumber", "Ce numéro RPPS est déjà inscrit.")));
	}

	/**
	 * The same idea as {@code HealthController} reporting {@code database: down}: when
	 * MySQL is stopped the form says so in French instead of surfacing a stack trace.
	 *
	 * <p>
	 * This does not swallow the duplicate case above. Spring resolves an
	 * {@code @ExceptionHandler} by walking up the exception hierarchy and taking the
	 * closest match, and {@code DuplicateKeyException} is a {@code DataAccessException}
	 * whose own handler is closer.
	 */
	@ExceptionHandler(DataAccessException.class)
	@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
	Errors onDatabaseUnavailable(DataAccessException ex) {
		logger.error("Could not store the registration", ex);
		return new Errors(
				List.of(new FieldError(null, "Le service est momentanément indisponible. Merci de réessayer.")));
	}

	record Created(long id) {
	}

	record Errors(List<FieldError> errors) {
	}

	/** Carries the field errors from the handler method to the 400 above. */
	static class InvalidRegistrationException extends RuntimeException {

		private final List<FieldError> errors;

		InvalidRegistrationException(List<FieldError> errors) {
			this.errors = errors;
		}

		List<FieldError> errors() {
			return this.errors;
		}

	}

}
