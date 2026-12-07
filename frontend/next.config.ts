import type { NextConfig } from "next";

// Where the Spring Boot API runs. In Docker this becomes http://app:8080.
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // The browser calls /api/... on this site, and Next.js forwards it to the backend.
  // To the browser it is all one site, so the backend needs no CORS rules.
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
};

export default nextConfig;