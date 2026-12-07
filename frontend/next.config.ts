import type { NextConfig } from "next";

// Where the Spring Boot API runs. In Docker this becomes http://app:8080.
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // The browser calls /api/... on this site, and Next.js forwards it to the backend.
  // To the browser it is all one site, so the backend needs no CORS rules.
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
  experimental: {
    // The local AI model can take a few minutes on a CPU, especially on its first
    // request. The default limit of 30 seconds would cut those answers off.
    proxyTimeout: 300_000,
  },
};

export default nextConfig;