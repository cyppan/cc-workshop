#!/usr/bin/env node
// Drives the running app in a real browser and asserts the whole chain is up:
// browser -> Vite proxy -> Spring Boot -> MySQL.
//
//   cd frontend && node e2e/smoke.mjs
//
// Exits 0 only if every row reports "up" and the page logged no errors.
// Lives here rather than in the skill directory so that `import "playwright"`
// resolves against frontend/node_modules.
import { mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { chromium } from "playwright";

const BASE_URL = process.env.BASE_URL ?? "http://localhost:5173";
const EXPECTED = ["API", "MySQL"];

const shotDir = join(dirname(fileURLToPath(import.meta.url)), "screenshots");
mkdirSync(shotDir, { recursive: true });
const shotPath = join(shotDir, "walking-skeleton.png");

const browser = await chromium.launch();
const page = await browser.newPage();

// A page can render its shell while every fetch fails, so collect errors and
// treat them as a failure rather than trusting the screenshot alone.
const errors = [];
page.on("console", (m) => m.type() === "error" && errors.push(m.text()));
page.on("pageerror", (e) => errors.push(String(e)));

let failure = null;
try {
  await page.goto(BASE_URL, { waitUntil: "domcontentloaded" });

  // The rows only appear once GET /api/health resolves, so wait on the row
  // rather than on network idle — Vite's HMR socket means idle never settles.
  await page.locator(".row").first().waitFor({ timeout: 20_000 });

  const rows = Object.fromEntries(
    await page
      .locator(".row")
      .evaluateAll((els) =>
        els.map((el) => [
          el.querySelector(".label")?.textContent?.trim(),
          el.querySelector(".value")?.textContent?.trim(),
        ]),
      ),
  );

  await page.screenshot({ path: shotPath, fullPage: true });

  for (const label of EXPECTED) {
    if (!(label in rows)) {
      failure = `no "${label}" row on the page (found: ${Object.keys(rows).join(", ") || "none"})`;
      break;
    }
    if (rows[label] !== "up") {
      failure =
        label === "MySQL"
          ? `MySQL reports "${rows[label]}" — is it running? \`mise run db\``
          : `${label} reports "${rows[label]}", expected "up"`;
      break;
    }
  }

  console.log(
    Object.entries(rows)
      .map(([k, v]) => `  ${k.padEnd(8)} ${v}`)
      .join("\n"),
  );
  console.log(`  screenshot -> ${shotPath}`);
} catch (error) {
  failure = `could not reach ${BASE_URL}: ${error.message.split("\n")[0]}. Is \`mise run dev\` running?`;
} finally {
  await browser.close();
}

if (errors.length > 0) {
  console.error(`\nconsole errors:\n${errors.map((e) => `  ${e}`).join("\n")}`);
}
if (failure) {
  console.error(`\nsmoke FAILED: ${failure}`);
  process.exit(1);
}
if (errors.length > 0) {
  console.error("\nsmoke FAILED: the page logged errors");
  process.exit(1);
}
console.log("\nsmoke OK");
