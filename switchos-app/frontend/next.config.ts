import type { NextConfig } from "next";

const apiOrigin = process.env.SWITCHOS_API_ORIGIN ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  allowedDevOrigins: ["*.ngrok-free.app", "*.ngrok.app", "*.ngrok.io", "*.trycloudflare.com"],
  cacheComponents: true,
  partialPrefetching: true,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
  async rewrites() {
    return [
      { source: "/api/v1/:path*", destination: `${apiOrigin}/api/v1/:path*` },
      { source: "/oauth2/:path*", destination: `${apiOrigin}/oauth2/:path*` },
      { source: "/login/oauth2/:path*", destination: `${apiOrigin}/login/oauth2/:path*` },
    ];
  },
};

export default nextConfig;
