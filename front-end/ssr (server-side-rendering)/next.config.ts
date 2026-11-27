import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // Next 16 caches nothing implicitly: every cached read is opted in with 'use cache'.
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
};

export default nextConfig;
