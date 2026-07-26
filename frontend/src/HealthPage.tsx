import { useEffect, useState } from "react";

type Health = {
  service: string;
  database: string;
};

type Probe =
  | { status: "loading" }
  | { status: "reached"; health: Health }
  | { status: "unreachable"; reason: string };

export default function HealthPage() {
  const [probe, setProbe] = useState<Probe>({ status: "loading" });

  useEffect(() => {
    // Relative URL on purpose — Vite proxies /api to Spring Boot in dev.
    fetch("/api/health")
      .then(async (response) => {
        if (!response.ok) {
          throw new Error(`the API answered ${response.status}`);
        }
        return (await response.json()) as Health;
      })
      .then((health) => setProbe({ status: "reached", health }))
      .catch((error: unknown) =>
        setProbe({
          status: "unreachable",
          reason: error instanceof Error ? error.message : "unknown error",
        }),
      );
  }, []);

  return (
    // The document is French now, but the walking-skeleton copy stays English.
    <main lang="en">
      <h1>Walking skeleton</h1>
      <p className="lede">
        This page calls <code>GET /api/health</code>, so you can see each link of the chain —
        browser, Vite proxy, Spring Boot, MySQL — working or not.
      </p>

      {probe.status === "loading" && <p className="hint">Contacting the API…</p>}

      {probe.status === "unreachable" && (
        <>
          <Row label="API" value="unreachable" state="down" />
          <p className="hint">
            {probe.reason}. Start the backend with <code>mise run dev</code>.
          </p>
        </>
      )}

      {probe.status === "reached" && (
        <>
          <Row label="API" value="up" state="up" />
          <Row
            label="MySQL"
            value={probe.health.database}
            state={probe.health.database === "up" ? "up" : "down"}
          />
          {probe.health.database === "down" && (
            <p className="hint">
              Spring Boot is running but cannot reach MySQL. Start it with <code>mise run db</code>.
            </p>
          )}
          <p className="hint">
            Answered by <code>{probe.health.service}</code>, which is how you know the response came
            from Spring Boot and not something else on :8080.
          </p>
        </>
      )}
    </main>
  );
}

function Row({ label, value, state }: { label: string; value: string; state: "up" | "down" }) {
  return (
    <div className="row">
      <span className="label">{label}</span>
      <span className={`value ${state}`}>{value}</span>
    </div>
  );
}
