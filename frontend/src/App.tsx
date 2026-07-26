import { BrowserRouter, Link, NavLink, Route, Routes } from "react-router";
import "./App.css";
import HealthPage from "./HealthPage.tsx";
import RegistrationPage from "./RegistrationPage.tsx";

export default function App() {
  return (
    <BrowserRouter>
      <header className="topbar">
        <nav aria-label="Navigation principale">
          {/* `end` matters: without it the NavLink to "/" is active on every route. */}
          <NavLink to="/" className="nav-link" end>
            État du système
          </NavLink>
          <NavLink to="/inscription" className="nav-link">
            Inscription
          </NavLink>
        </nav>
      </header>

      <Routes>
        <Route path="/" element={<HealthPage />} />
        <Route path="/inscription" element={<RegistrationPage />} />
        {/* Without a catch-all an unknown path renders nothing and React Router warns on
            the console — which e2e/smoke.mjs treats as a failure. */}
        <Route path="*" element={<NotFound />} />
      </Routes>
    </BrowserRouter>
  );
}

function NotFound() {
  return (
    <main lang="fr">
      <h1>Page introuvable</h1>
      <p className="lede">
        Cette adresse ne correspond à aucune page. <Link to="/">Revenir à l’accueil</Link>.
      </p>
    </main>
  );
}
