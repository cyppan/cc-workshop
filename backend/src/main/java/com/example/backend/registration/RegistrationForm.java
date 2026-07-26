package com.example.backend.registration;

import java.util.Locale;

/**
 * The request body of {@code POST /api/registrations}. Every component is nullable
 * because it arrives straight off the wire; {@link #normalized()} turns the raw form into
 * the canonical values that get validated and stored, so nothing downstream has to think
 * about null.
 *
 * <p>
 * The component names are four things at once: the JSON field names, the named parameters
 * of the insert in {@link RegistrationStore}, the {@code field} values of the errors the
 * form renders, and the {@code id} attributes of its inputs. Renaming one renames all
 * four.
 *
 * <p>
 * Identifiers stay English and values travel as unaccented slugs
 * ({@code masseur-kinesitherapeute}, {@code secteur-1}). The accented labels the
 * practitioner actually reads live in the frontend.
 */
record RegistrationForm(String civility, String lastName, String firstName, String email, String phone,
		String profession, String rppsNumber, String practiceAddress, String postalCode, String city,
		String siretNumber, String sector, Boolean gdprConsent) {

	/**
	 * Trims everything, lowercases the components that are identifiers rather than prose,
	 * and reduces the numbers to their digits -- so "12 345 678 901" and "12345678901"
	 * are the same RPPS number and the unique index really does catch the second
	 * submission.
	 */
	RegistrationForm normalized() {
		return new RegistrationForm(lowercase(this.civility), trimmed(this.lastName), trimmed(this.firstName),
				lowercase(this.email), nationalPhone(this.phone), lowercase(this.profession), digits(this.rppsNumber),
				trimmed(this.practiceAddress), digits(this.postalCode), trimmed(this.city), digits(this.siretNumber),
				lowercase(this.sector), this.gdprConsent);
	}

	/**
	 * Null becomes empty, so every rule in {@link RegistrationValidator} can skip the
	 * null check.
	 */
	private static String trimmed(String value) {
		return (value != null) ? value.trim() : "";
	}

	/**
	 * Lowercasing the local part of an address is technically lossy, and is what every
	 * registration form does, because the alternative is two accounts that look
	 * identical.
	 */
	private static String lowercase(String value) {
		return trimmed(value).toLowerCase(Locale.ROOT);
	}

	private static String digits(String value) {
		return trimmed(value).replaceAll("\\D", "");
	}

	/**
	 * Accepts the shapes a French phone number is actually typed in -- spaces, dots,
	 * "+33" and "0033" -- and reduces them all to the ten-digit national number.
	 */
	private static String nationalPhone(String value) {
		String digits = digits(value);
		if (digits.startsWith("00")) {
			digits = digits.substring(2);
		}
		if (digits.length() == 11 && digits.startsWith("33")) {
			return "0" + digits.substring(2);
		}
		return digits;
	}

}
