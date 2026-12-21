import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  cacheComponents: true,
  partialPrefetching: true,
  async rewrites() {
    const apiOrigin = (process.env.API_INTERNAL_URL ?? "http://localhost:8080").replace(/\/+$/, "");
    return [{
      source: "/api/v1/:path*",
      destination: `${apiOrigin}/api/v1/:path*`,
    }];
  },
  experimental: {
    agentUpgrade: "security",
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
