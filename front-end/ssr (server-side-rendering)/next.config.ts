import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // Next 16 caches nothing implicitly: every cached read is opted in with 'use cache'.
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
  images: {
    remotePatterns: [new URL("https://www.artic.edu/iiif/2/**")],
  },
};

export default nextConfig;
