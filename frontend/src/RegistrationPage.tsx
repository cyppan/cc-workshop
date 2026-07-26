import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import { Link } from "react-router";
import "./RegistrationPage.css";

// The wire contract of POST /api/registrations. These keys are also the input id/name
// attributes and the `field` values the backend sends back in its error list, so all three
// stay in step by construction.
type Registration = {
  civility: string;
  lastName: string;
  firstName: string;
  email: string;
  phone: string;
  profession: string;
  rppsNumber: string;
  practiceAddress: string;
  postalCode: string;
  city: string;
  siretNumber: string;
  sector: string;
  gdprConsent: boolean;
};

// `field` is null when the problem is not attributable to one input — a database outage,
// for instance. Those render in the summary instead of next to an input.
type FieldError = {
  field: string | null;
  message: string;
};

type Submission =
  | { status: "idle" }
  | { status: "submitting" }
  | { status: "rejected"; errors: FieldError[] }
  | { status: "submitted" }
  | { status: "failed"; reason: string };

type Option = {
  value: string;
  label: string;
};

const BLANK: Registration = {
  civility: "",
  lastName: "",
  firstName: "",
  email: "",
  phone: "",
  profession: "",
  rppsNumber: "",
  practiceAddress: "",
  postalCode: "",
  city: "",
  siretNumber: "",
  sector: "",
  gdprConsent: false,
};

// Values are unaccented slugs and labels are French: the wire format stays ASCII, and
// RegistrationValidator on the backend holds the same lists.
const CIVILITIES: Option[] = [
  { value: "docteur", label: "Dr" },
  { value: "madame", label: "Mme" },
  { value: "monsieur", label: "M." },
];

const PROFESSIONS: Option[] = [
  { value: "medecin", label: "Médecin" },
  { value: "chirurgien-dentiste", label: "Chirurgien-dentiste" },
  { value: "sage-femme", label: "Sage-femme" },
  { value: "infirmier", label: "Infirmier / Infirmière" },
  { value: "masseur-kinesitherapeute", label: "Masseur-kinésithérapeute" },
  { value: "pedicure-podologue", label: "Pédicure-podologue" },
  { value: "orthophoniste", label: "Orthophoniste" },
  { value: "orthoptiste", label: "Orthoptiste" },
  { value: "pharmacien", label: "Pharmacien / Pharmacienne" },
];

const SECTEURS: Option[] = [
  { value: "secteur-1", label: "Secteur 1" },
  { value: "secteur-2", label: "Secteur 2" },
  { value: "non-conventionne", label: "Non conventionné" },
];

// Where a summary link should send focus. A text field owns its field name as an id, but a
// radio group has one id per option, so it points at the first.
const ANCHORS: Record<string, string> = {
  civility: "civility-docteur",
  sector: "sector-secteur-1",
};

export default function RegistrationPage() {
  const [values, setValues] = useState<Registration>(BLANK);
  const [submission, setSubmission] = useState<Submission>({ status: "idle" });
  const summaryRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    // Move focus to the summary, so a keyboard or screen-reader user is told the submit
    // failed instead of being left at the bottom of a form that looks unchanged.
    if (submission.status === "rejected" || submission.status === "failed") {
      summaryRef.current?.focus();
    }
  }, [submission]);

  function patch(changes: Partial<Registration>) {
    setValues((current) => ({ ...current, ...changes }));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmission({ status: "submitting" });
    try {
      // Relative URL on purpose — Vite proxies /api to Spring Boot in dev.
      const response = await fetch("/api/registrations", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(values),
      });
      if (response.ok) {
        setSubmission({ status: "submitted" });
        setValues(BLANK);
        return;
      }
      // 400, 409 and 503 all answer with the same {"errors":[…]} body, so one branch
      // renders all three and the messages the user reads are always the server's.
      const errors = await readErrors(response);
      if (errors.length > 0) {
        setSubmission({ status: "rejected", errors });
        return;
      }
      throw new Error(`le serveur a répondu ${response.status}`);
    } catch (error: unknown) {
      setSubmission({
        status: "failed",
        reason: error instanceof Error ? error.message : "erreur inconnue",
      });
    }
  }

  if (submission.status === "submitted") {
    return (
      <main lang="fr">
        <h1>Inscription enregistrée</h1>
        <p className="notice success" role="status">
          Merci, votre demande d’inscription est enregistrée. Nous vérifions vos numéros RPPS et
          SIRET, puis vous recevrez un e-mail de confirmation.
        </p>
        <button type="button" onClick={() => setSubmission({ status: "idle" })}>
          Inscrire un autre praticien
        </button>
        <p className="hint">
          <Link to="/">Revenir à l’état du système</Link>
        </p>
      </main>
    );
  }

  // Errors are only ever cleared by the next submit. The server is the authority on what is
  // valid, so clearing one as the user types would assert knowledge we do not have.
  const fieldErrors = new Map<string, string>();
  const generalErrors: string[] = [];
  if (submission.status === "rejected") {
    for (const error of submission.errors) {
      if (error.field !== null && error.field in BLANK) {
        fieldErrors.set(error.field, error.message);
      } else {
        // Not silently dropped: an unrecognised field would otherwise vanish, and that is
        // exactly the mismatch worth seeing.
        generalErrors.push(error.message);
      }
    }
  }
  const submitting = submission.status === "submitting";

  return (
    <main lang="fr">
      <h1>Inscription des praticiens libéraux</h1>
      <p className="lede">
        Renseignez vos informations professionnelles. Le formulaire les envoie à{" "}
        <code>POST /api/registrations</code>, qui a le dernier mot sur ce qui est valide.
      </p>

      {submission.status === "rejected" && (
        <div className="notice error" role="alert" tabIndex={-1} ref={summaryRef}>
          <strong>Votre inscription n’a pas pu être enregistrée.</strong>
          {fieldErrors.size > 0 && (
            <p>
              {fieldErrors.size === 1
                ? "Corrigez le champ signalé ci-dessous :"
                : `Corrigez les ${fieldErrors.size} champs signalés ci-dessous :`}
            </p>
          )}
          <ul>
            {submission.errors.map((error) => (
              <li key={`${error.field ?? "general"}-${error.message}`}>
                {error.field !== null && fieldErrors.has(error.field) ? (
                  <a href={`#${ANCHORS[error.field] ?? error.field}`}>{error.message}</a>
                ) : (
                  error.message
                )}
              </li>
            ))}
          </ul>
          {generalErrors.length > 0 && fieldErrors.size === 0 && (
            <p className="field-hint">Rien à corriger de votre côté — réessayez dans un instant.</p>
          )}
        </div>
      )}

      {submission.status === "failed" && (
        <div className="notice error" role="alert" tabIndex={-1} ref={summaryRef}>
          <strong>Le serveur est injoignable.</strong>
          <p>
            {submission.reason}. Vérifiez que l’API tourne — <code>mise run dev</code>.
          </p>
        </div>
      )}

      {/* noValidate on purpose: the server owns validation, so every message the user reads
          is one of ours, in French. Leave it off and the browser interposes its own
          validation bubbles in its own locale, giving two error systems in two languages.
          The constraint attributes below stay for keyboards, autofill and screen readers. */}
      <form className="form" onSubmit={handleSubmit} noValidate aria-busy={submitting}>
        <RadioGroup
          name="civility"
          legend="Civilité"
          options={CIVILITIES}
          value={values.civility}
          error={fieldErrors.get("civility")}
          onChange={(civility) => patch({ civility })}
        />

        <div className="field-pair">
          <TextField
            name="lastName"
            label="Nom"
            value={values.lastName}
            error={fieldErrors.get("lastName")}
            maxLength={100}
            autoComplete="family-name"
            onChange={(lastName) => patch({ lastName })}
          />
          <TextField
            name="firstName"
            label="Prénom"
            value={values.firstName}
            error={fieldErrors.get("firstName")}
            maxLength={100}
            autoComplete="given-name"
            onChange={(firstName) => patch({ firstName })}
          />
        </div>

        <TextField
          name="email"
          label="Adresse e-mail"
          type="email"
          value={values.email}
          error={fieldErrors.get("email")}
          maxLength={255}
          autoComplete="email"
          onChange={(email) => patch({ email })}
        />

        <TextField
          name="phone"
          label="Téléphone"
          type="tel"
          hint="Numéro professionnel, par exemple 01 23 45 67 89."
          value={values.phone}
          error={fieldErrors.get("phone")}
          autoComplete="tel"
          onChange={(phone) => patch({ phone })}
        />

        <SelectField
          name="profession"
          label="Profession"
          options={PROFESSIONS}
          value={values.profession}
          error={fieldErrors.get("profession")}
          onChange={(profession) => patch({ profession })}
        />

        <TextField
          name="rppsNumber"
          label="Numéro RPPS"
          hint="11 chiffres, celui qui figure sur votre carte CPS."
          value={values.rppsNumber}
          error={fieldErrors.get("rppsNumber")}
          numeric
          onChange={(rppsNumber) => patch({ rppsNumber })}
        />

        <TextField
          name="practiceAddress"
          label="Adresse du cabinet"
          value={values.practiceAddress}
          error={fieldErrors.get("practiceAddress")}
          maxLength={255}
          autoComplete="street-address"
          onChange={(practiceAddress) => patch({ practiceAddress })}
        />

        <div className="field-pair">
          <TextField
            name="postalCode"
            label="Code postal"
            value={values.postalCode}
            error={fieldErrors.get("postalCode")}
            numeric
            autoComplete="postal-code"
            onChange={(postalCode) => patch({ postalCode })}
          />
          <TextField
            name="city"
            label="Ville"
            value={values.city}
            error={fieldErrors.get("city")}
            maxLength={100}
            autoComplete="address-level2"
            onChange={(city) => patch({ city })}
          />
        </div>

        <TextField
          name="siretNumber"
          label="Numéro SIRET"
          hint="14 chiffres, celui de votre cabinet."
          value={values.siretNumber}
          error={fieldErrors.get("siretNumber")}
          numeric
          onChange={(siretNumber) => patch({ siretNumber })}
        />

        <RadioGroup
          name="sector"
          legend="Secteur conventionné"
          options={SECTEURS}
          value={values.sector}
          error={fieldErrors.get("sector")}
          onChange={(sector) => patch({ sector })}
        />

        <Consent
          checked={values.gdprConsent}
          error={fieldErrors.get("gdprConsent")}
          onChange={(gdprConsent) => patch({ gdprConsent })}
        />

        <button type="submit" disabled={submitting}>
          {submitting ? "Envoi en cours…" : "Envoyer mon inscription"}
        </button>
      </form>
    </main>
  );
}

function TextField({
  name,
  label,
  value,
  error,
  onChange,
  hint,
  type = "text",
  numeric = false,
  maxLength,
  autoComplete,
}: {
  name: string;
  label: string;
  value: string;
  error: string | undefined;
  onChange: (value: string) => void;
  hint?: string;
  type?: "text" | "email" | "tel";
  numeric?: boolean;
  maxLength?: number;
  autoComplete?: string;
}) {
  return (
    <div className="field">
      <label htmlFor={name}>{label}</label>
      {hint && (
        <p className="field-hint" id={`${name}-hint`}>
          {hint}
        </p>
      )}
      {/* `numeric` only picks the mobile keypad. No pattern or maxLength on the digit
          fields: the backend accepts "12 345 678 901" and strips the spaces itself, so
          constraining the input here would reject what the API happily takes. */}
      <input
        id={name}
        name={name}
        type={type}
        value={value}
        required
        inputMode={numeric ? "numeric" : undefined}
        maxLength={maxLength}
        autoComplete={autoComplete}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(name, hint !== undefined, error !== undefined)}
        onChange={(event) => onChange(event.target.value)}
      />
      <FieldMessage name={name} error={error} />
    </div>
  );
}

function SelectField({
  name,
  label,
  options,
  value,
  error,
  onChange,
}: {
  name: string;
  label: string;
  options: Option[];
  value: string;
  error: string | undefined;
  onChange: (value: string) => void;
}) {
  return (
    <div className="field">
      <label htmlFor={name}>{label}</label>
      <select
        id={name}
        name={name}
        value={value}
        required
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(name, false, error !== undefined)}
        onChange={(event) => onChange(event.target.value)}
      >
        <option value="">— Sélectionnez une profession —</option>
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <FieldMessage name={name} error={error} />
    </div>
  );
}

function RadioGroup({
  name,
  legend,
  options,
  value,
  error,
  onChange,
}: {
  name: string;
  legend: string;
  options: Option[];
  value: string;
  error: string | undefined;
  onChange: (value: string) => void;
}) {
  return (
    // fieldset + legend is what names the group; aria-invalid goes on the radios
    // themselves, which is where ARIA actually supports it.
    <fieldset aria-describedby={describedBy(name, false, error !== undefined)}>
      <legend>{legend}</legend>
      <div className="options">
        {options.map((option) => (
          <div className="option" key={option.value}>
            <input
              id={`${name}-${option.value}`}
              name={name}
              type="radio"
              value={option.value}
              checked={value === option.value}
              required
              aria-invalid={error ? true : undefined}
              onChange={() => onChange(option.value)}
            />
            <label htmlFor={`${name}-${option.value}`}>{option.label}</label>
          </div>
        ))}
      </div>
      <FieldMessage name={name} error={error} />
    </fieldset>
  );
}

function Consent({
  checked,
  error,
  onChange,
}: {
  checked: boolean;
  error: string | undefined;
  onChange: (checked: boolean) => void;
}) {
  return (
    <div className="field consent">
      <input
        id="gdprConsent"
        name="gdprConsent"
        type="checkbox"
        checked={checked}
        required
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy("gdprConsent", true, error !== undefined)}
        onChange={(event) => onChange(event.target.checked)}
      />
      <div>
        <label htmlFor="gdprConsent">
          J’accepte que ces informations soient utilisées pour traiter ma demande d’inscription,
          conformément à la politique de confidentialité.
        </label>
        <p className="field-hint" id="gdprConsent-hint">
          Vous pouvez retirer votre consentement à tout moment en nous écrivant.
        </p>
        <FieldMessage name="gdprConsent" error={error} />
      </div>
    </div>
  );
}

function FieldMessage({ name, error }: { name: string; error: string | undefined }) {
  if (!error) {
    return null;
  }
  return (
    <p className="field-error" id={`${name}-error`}>
      {error}
    </p>
  );
}

// Hint first, then error, so assistive technology reads the guidance before the complaint.
// Returns undefined rather than "" so React omits the attribute entirely.
function describedBy(name: string, hasHint: boolean, hasError: boolean) {
  const ids = [hasHint ? `${name}-hint` : "", hasError ? `${name}-error` : ""].filter(
    (id) => id !== "",
  );
  return ids.length > 0 ? ids.join(" ") : undefined;
}

// A failure body we cannot read is a transport problem, not a validation problem, so it
// falls through to the "failed" branch rather than showing an empty summary.
async function readErrors(response: Response) {
  try {
    const body = (await response.json()) as { errors?: FieldError[] };
    return body.errors ?? [];
  } catch {
    return [];
  }
}
