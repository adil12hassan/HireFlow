import type { NextConfig } from "next";

// The browser calls /api/v1 on the website's own origin and Next.js
// forwards it to the Java server. This keeps the session cookies
// first-party; cookies set by a different site (onrender.com seen from
// vercel.app) are blocked by many browsers even with SameSite=None.
const API_TARGET = (
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4988"
).replace(/\/+$/, "");

const nextConfig: NextConfig = {
  async rewrites() {
    return [
      {
        source: "/api/v1/:path*",
        destination: `${API_TARGET}/api/v1/:path*`,
      },
    ];
  },
  /* config options here */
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
};

export default nextConfig;
