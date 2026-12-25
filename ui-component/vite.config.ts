import react from "@vitejs/plugin-react";
import { defineConfig, loadEnv, type ProxyOptions } from "vite";

export default defineConfig(({ mode }) => {
  const { BACKEND_URL = "http://localhost:8080" } = loadEnv(mode, process.cwd(), "BACKEND_");
  const gateway: ProxyOptions = {
    target: BACKEND_URL,
    configure: (proxy) => {
      // The browser only talks to this address, so the gateway's cross-site rules do not apply.
      // With the header left in, the gateway would refuse PATCH, which updates patients.
      proxy.on("proxyReq", (request) => request.removeHeader("origin"));
    },
  };
  return {
    plugins: [react()],
    server: { port: 5173, proxy: { "/api": gateway } },
    preview: { port: 5173, proxy: { "/api": gateway } },
  };
});
