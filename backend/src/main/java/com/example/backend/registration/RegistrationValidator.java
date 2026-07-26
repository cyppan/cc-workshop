package com.example.backend.registration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Hand-rolled validation. Bean Validation is deliberately not a dependency -- there is no
 * {@code spring-boot-starter-validation} and no {@code @Valid} anywhere -- so the rules
 * live here as plain code, which also means they are unit-testable without a Spring
 * context.
 *
 * <p>
 * The messages are the only French in the backend: they reach the practitioner unchanged.
 *
 * <p>
 * This class is also the single source of truth for the allowed values of the three
 * choice fields. {@code schema.sql} deliberately has no CHECK constraints, so an unknown
 * value is a 400 with a message rather than a 500 out of MySQL.
 */
final class RegistrationValidator {

	static final Set<String> CIVILITIES = Set.of("docteur", "madame", "monsieur");

	static final Set<String> PROFESSIONS = Set.of("medecin", "chirurgien-dentiste", "sage-femme", "infirmier",
			"masseur-kinesitherapeute", "pedicure-podologue", "orthophoniste", "orthoptiste", "pharmacien");

	static final Set<String> SECTORS = Set.of("secteur-1", "secteur-2", "non-conventionne");

	/**
	 * Pragmatic rather than RFC 5322: one @, no whitespace, a dotted domain. Anything
	 * stricter starts rejecting addresses that work.
	 */
	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$");

	/**
	 * The ten-digit national form that {@code RegistrationForm.normalized()} produces.
	 */
	private static final Pattern PHONE = Pattern.compile("^0[1-9]\\d{8}$");

	private static final Pattern FIVE_DIGITS = Pattern.compile("^\\d{5}$");

	private static final Pattern ELEVEN_DIGITS = Pattern.compile("^\\d{11}$");

	/**
	 * Length only, deliberately no Luhn check: a SIRET number is Luhn-valid except for La
	 * Poste, whose établissements famously fail it, so checking would reject real
	 * numbers. The RPPS number has no check digit at all.
	 */
	private static final Pattern FOURTEEN_DIGITS = Pattern.compile("^\\d{14}$");

	private RegistrationValidator() {
	}

	/**
	 * Validates an already-normalised form and returns one error per offending field, in
	 * the order the form presents them, so the summary reads top to bottom.
	 */
	static List<FieldError> validate(RegistrationForm form) {
		List<FieldError> errors = new ArrayList<>();
		requireOneOf(errors, "civility", form.civility(), CIVILITIES, "Veuillez sélectionner une civilité.");
		requireText(errors, "lastName", form.lastName(), 100, "Le nom est obligatoire.",
				"Le nom ne doit pas dépasser 100 caractères.");
		requireText(errors, "firstName", form.firstName(), 100, "Le prénom est obligatoire.",
				"Le prénom ne doit pas dépasser 100 caractères.");
		requirePattern(errors, "email", form.email(), EMAIL, 255, "L'adresse e-mail est obligatoire.",
				"L'adresse e-mail n'est pas valide.");
		requirePattern(errors, "phone", form.phone(), PHONE, 20, "Le numéro de téléphone est obligatoire.",
				"Le numéro de téléphone n'est pas valide (ex. 01 23 45 67 89).");
		requireOneOf(errors, "profession", form.profession(), PROFESSIONS, "Veuillez sélectionner une profession.");
		requirePattern(errors, "rppsNumber", form.rppsNumber(), ELEVEN_DIGITS, 11, "Le numéro RPPS est obligatoire.",
				"Le numéro RPPS doit comporter 11 chiffres.");
		requireText(errors, "practiceAddress", form.practiceAddress(), 255, "L'adresse du cabinet est obligatoire.",
				"L'adresse du cabinet ne doit pas dépasser 255 caractères.");
		requirePattern(errors, "postalCode", form.postalCode(), FIVE_DIGITS, 5, "Le code postal est obligatoire.",
				"Le code postal doit comporter 5 chiffres.");
		requireText(errors, "city", form.city(), 100, "La ville est obligatoire.",
				"La ville ne doit pas dépasser 100 caractères.");
		requirePattern(errors, "siretNumber", form.siretNumber(), FOURTEEN_DIGITS, 14,
				"Le numéro SIRET est obligatoire.", "Le numéro SIRET doit comporter 14 chiffres.");
		requireOneOf(errors, "sector", form.sector(), SECTORS, "Veuillez sélectionner un secteur conventionné.");
		if (!Boolean.TRUE.equals(form.gdprConsent())) {
			errors.add(new FieldError("gdprConsent",
					"Vous devez accepter le traitement de vos données pour vous inscrire."));
		}
		return errors;
	}

	private static void requireText(List<FieldError> errors, String field, String value, int maxLength, String missing,
			String tooLong) {
		if (value.isEmpty()) {
			errors.add(new FieldError(field, missing));
		}
		else if (value.length() > maxLength) {
			errors.add(new FieldError(field, tooLong));
		}
	}

	/**
	 * The length check comes first so an over-long value is a 400 rather than a
	 * truncation error from MySQL, and reuses the "not valid" message -- which is the
	 * right thing to tell someone who pasted 300 characters into an e-mail field.
	 */
	private static void requirePattern(List<FieldError> errors, String field, String value, Pattern pattern,
			int maxLength, String missing, String invalid) {
		if (value.isEmpty()) {
			errors.add(new FieldError(field, missing));
		}
		else if (value.length() > maxLength || !pattern.matcher(value).matches()) {
			errors.add(new FieldError(field, invalid));
		}
	}

	/**
	 * One message covers both empty and unknown: a select can only be left blank or set
	 * to a real option, so "Veuillez sélectionner..." is right either way.
	 */
	private static void requireOneOf(List<FieldError> errors, String field, String value, Set<String> allowed,
			String message) {
		if (!allowed.contains(value)) {
			errors.add(new FieldError(field, message));
		}
	}

}
