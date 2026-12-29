import tailwind from "@tailwindcss/vite";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
export default defineConfig({
  plugins: [react(), tailwind()],
  server: {
    proxy: { "/api": process.env.API_TARGET || "http://localhost:8080" },
  },
});
