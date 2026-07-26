package com.example.backend.registration;

/**
 * One thing the practitioner has to fix, in French, addressed to the input that has to
 * fix it. The {@code field} is a component name of {@link RegistrationForm}, which is
 * also the JSON field name and the {@code id} of the matching input in the form.
 *
 * <p>
 * A null {@code field} means the problem is not attributable to one input, and the form
 * shows the message as a banner instead.
 */
record FieldError(String field, String message) {
}
