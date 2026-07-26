import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Everything under /api is forwarded to the Spring Boot app. The browser
    // only ever talks to localhost:5173, so there is no API base URL to
    // configure in the frontend and no CORS to set up in the backend.
    proxy: {
      "/api": "http://localhost:8080",
    },
  },
});
