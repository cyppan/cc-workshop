import { BrowserRouter, Link, Route, Routes } from "react-router";
import "./App.css";
import HealthPage from "./HealthPage.tsx";

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<HealthPage />} />
        {/* Without a catch-all an unknown path renders nothing and React Router warns on
            the console — which e2e/smoke.mjs treats as a failure. */}
        <Route path="*" element={<NotFound />} />
      </Routes>
    </BrowserRouter>
  );
}

function NotFound() {
  return (
    <main>
      <h1>Page not found</h1>
      <p className="lede">
        This address does not match any page. <Link to="/">Back to the walking skeleton</Link>.
      </p>
    </main>
  );
}
