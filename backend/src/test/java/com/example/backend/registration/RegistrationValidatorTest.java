package com.example.backend.registration;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Where each field's rules are pinned down exhaustively. No Spring context, because
 * hand-rolled validation is plain code -- which is half the reason it is hand-rolled.
 *
 * <p>
 * Every case goes through {@code normalized()} first, since that is the validator's
 * contract: it is given a form whose values are already trimmed and reduced to digits.
 */
class RegistrationValidatorTest {

	@Test
	void acceptsAFullyValidForm() {
		assertThat(messagesFor(valid())).isEmpty();
	}

	@Test
	void reportsOneErrorPerMissingFieldInTheOrderTheFormPresentsThem() {
		RegistrationForm empty = new RegistrationForm(null, null, null, null, null, null, null, null, null, null, null,
				null, null);

		assertThat(fieldsFor(empty)).containsExactly("civility", "lastName", "firstName", "email", "phone",
				"profession", "rppsNumber", "practiceAddress", "postalCode", "city", "siretNumber", "sector",
				"gdprConsent");
	}

	@ParameterizedTest
	@ValueSource(strings = { "docteur", "madame", "monsieur" })
	void acceptsEveryCivility(String civility) {
		assertThat(messagesFor(formWith("civility", civility))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "medecin", "chirurgien-dentiste", "sage-femme", "infirmier", "masseur-kinesitherapeute",
			"pedicure-podologue", "orthophoniste", "orthoptiste", "pharmacien" })
	void acceptsEveryProfession(String profession) {
		assertThat(messagesFor(formWith("profession", profession))).isEmpty();
	}

	/**
	 * "Médecin" is rejected on purpose: it proves the frontend has to send the unaccented
	 * slug rather than the label the practitioner reads.
	 */
	@ParameterizedTest
	@ValueSource(strings = { "veterinaire", "", "Médecin", "médecin" })
	void rejectsAProfessionThatIsNotOneOfTheSlugs(String profession) {
		assertThat(messagesFor(formWith("profession", profession)))
			.containsExactly("Veuillez sélectionner une profession.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "secteur-1", "secteur-2", "non-conventionne" })
	void acceptsEverySector(String sector) {
		assertThat(messagesFor(formWith("sector", sector))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "1", "2", "", "secteur 1" })
	void rejectsASectorThatIsNotOneOfTheSlugs(String sector) {
		assertThat(messagesFor(formWith("sector", sector)))
			.containsExactly("Veuillez sélectionner un secteur conventionné.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "12345678901", "12 345 678 901" })
	void acceptsAnRppsNumberOfElevenDigitsHoweverItIsSpaced(String rppsNumber) {
		assertThat(messagesFor(formWith("rppsNumber", rppsNumber))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "1234567890", "123456789012", "1234567890a" })
	void rejectsAnRppsNumberThatIsNotElevenDigits(String rppsNumber) {
		assertThat(messagesFor(formWith("rppsNumber", rppsNumber)))
			.containsExactly("Le numéro RPPS doit comporter 11 chiffres.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "12345678901234", "123 456 789 01234" })
	void acceptsASiretNumberOfFourteenDigits(String siretNumber) {
		assertThat(messagesFor(formWith("siretNumber", siretNumber))).isEmpty();
	}

	/**
	 * "35600000000048" is a La Poste établissement, which fails the Luhn check every
	 * other SIRET passes. It has to be accepted, which is why there is no Luhn check.
	 */
	@Test
	void acceptsALaPosteSiretNumberThatWouldFailALuhnCheck() {
		assertThat(messagesFor(formWith("siretNumber", "35600000000048"))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "1234567890123", "123456789012345" })
	void rejectsASiretNumberThatIsNotFourteenDigits(String siretNumber) {
		assertThat(messagesFor(formWith("siretNumber", siretNumber)))
			.containsExactly("Le numéro SIRET doit comporter 14 chiffres.");
	}

	/**
	 * "01000" is the interesting one: a leading zero has to survive normalisation, which
	 * is also why the column is a CHAR rather than a number.
	 */
	@ParameterizedTest
	@ValueSource(strings = { "75008", "01000", "75 008" })
	void acceptsAPostalCodeOfFiveDigits(String postalCode) {
		assertThat(messagesFor(formWith("postalCode", postalCode))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "7500", "750080" })
	void rejectsAPostalCodeThatIsNotFiveDigits(String postalCode) {
		assertThat(messagesFor(formWith("postalCode", postalCode)))
			.containsExactly("Le code postal doit comporter 5 chiffres.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "0123456789", "01 23 45 67 89", "01.23.45.67.89", "+33 1 23 45 67 89", "0033123456789" })
	void acceptsAFrenchPhoneNumberInEveryShapeItIsTypedIn(String phone) {
		assertThat(messagesFor(formWith("phone", phone))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "0023456789", "123456789", "01234567890" })
	void rejectsAPhoneNumberThatIsNotAFrenchNationalNumber(String phone) {
		assertThat(messagesFor(formWith("phone", phone)))
			.containsExactly("Le numéro de téléphone n'est pas valide (ex. 01 23 45 67 89).");
	}

	@ParameterizedTest
	@ValueSource(strings = { "claire.dupont@example.fr", "Claire.Dupont@Example.FR", "c+cabinet@sous.domaine.fr" })
	void acceptsAnEmailWithOneAtAndADottedDomain(String email) {
		assertThat(messagesFor(formWith("email", email))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "pas-une-adresse", "claire@example", "claire dupont@example.fr", "claire@@example.fr" })
	void rejectsAnInvalidEmail(String email) {
		assertThat(messagesFor(formWith("email", email))).containsExactly("L'adresse e-mail n'est pas valide.");
	}

	@Test
	void rejectsAFormWhereConsentWasNotGiven() {
		RegistrationForm refused = withGdprConsent(false);
		RegistrationForm missing = withGdprConsent(null);
		String message = "Vous devez accepter le traitement de vos données pour vous inscrire.";

		assertThat(messagesFor(refused)).containsExactly(message);
		assertThat(messagesFor(missing)).containsExactly(message);
	}

	/**
	 * The length rule has to fire here rather than in MySQL, which would truncate the
	 * value or fail the insert instead of telling the practitioner what to fix.
	 */
	@Test
	void rejectsALastNameLongerThanTheColumn() {
		assertThat(messagesFor(formWith("lastName", "D".repeat(101))))
			.containsExactly("Le nom ne doit pas dépasser 100 caractères.");
	}

	@Test
	void ignoresSurroundingWhitespace() {
		assertThat(messagesFor(formWith("city", "   "))).containsExactly("La ville est obligatoire.");
	}

	private static List<String> messagesFor(RegistrationForm form) {
		return RegistrationValidator.validate(form.normalized()).stream().map(FieldError::message).toList();
	}

	private static List<String> fieldsFor(RegistrationForm form) {
		return RegistrationValidator.validate(form.normalized()).stream().map(FieldError::field).toList();
	}

	private static RegistrationForm valid() {
		return new RegistrationForm("docteur", "Dupont", "Claire", "claire.dupont@example.fr", "01 23 45 67 89",
				"medecin", "12345678901", "12 rue des Lilas", "75008", "Paris", "12345678901234", "secteur-1", true);
	}

	/**
	 * A valid form with one text field replaced, so each test names only the value it is
	 * about. One helper rather than twelve, since the components are all strings.
	 */
	private static RegistrationForm formWith(String field, String value) {
		RegistrationForm form = valid();
		return new RegistrationForm(field.equals("civility") ? value : form.civility(),
				field.equals("lastName") ? value : form.lastName(),
				field.equals("firstName") ? value : form.firstName(), field.equals("email") ? value : form.email(),
				field.equals("phone") ? value : form.phone(), field.equals("profession") ? value : form.profession(),
				field.equals("rppsNumber") ? value : form.rppsNumber(),
				field.equals("practiceAddress") ? value : form.practiceAddress(),
				field.equals("postalCode") ? value : form.postalCode(), field.equals("city") ? value : form.city(),
				field.equals("siretNumber") ? value : form.siretNumber(),
				field.equals("sector") ? value : form.sector(), form.gdprConsent());
	}

	private static RegistrationForm withGdprConsent(Boolean gdprConsent) {
		RegistrationForm form = valid();
		return new RegistrationForm(form.civility(), form.lastName(), form.firstName(), form.email(), form.phone(),
				form.profession(), form.rppsNumber(), form.practiceAddress(), form.postalCode(), form.city(),
				form.siretNumber(), form.sector(), gdprConsent);
	}

}
