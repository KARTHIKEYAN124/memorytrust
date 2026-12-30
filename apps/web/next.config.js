/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  compiler: {
    removeConsole: process.env.NODE_ENV === 'production',
  },
  headers: async () => {
    return [
      {
        source: '/api/:path*',
        headers: [
          {
            key: 'Cache-Control',
            value: 'private, no-store',
          },
          {
            key: 'X-Content-Type-Options',
            value: 'nosniff',
          },
          {
            key: 'X-Frame-Options',
            value: 'SAMEORIGIN',
          },
        ],
      },
    ];
  },
  rewrites: async () => {
    if (!process.env.MEMORYTRUST_CORE_URL) return [];
    return {
      beforeFiles: [
        {
          source: '/api/:path*',
          destination: `${process.env.MEMORYTRUST_CORE_URL}/api/:path*`,
        },
      ],
    };
  },
  env: {
    NEXT_PUBLIC_DEMO_ONLY: process.env.NEXT_PUBLIC_DEMO_ONLY || 'false',
    APP_VERSION: '1.0.0',
  },
};

module.exports = nextConfig;
