import type { Metadata } from 'next';
import { Providers } from '@/components/providers';
import '@/styles/globals.css';

export const metadata: Metadata = {
  title: 'MemoryTrust - Secure AI Memory Infrastructure',
  description: 'Self-repairing memory management for long-horizon AI agents',
  keywords: ['AI', 'Memory', 'Security', 'Trust', 'Agent'],
  authors: [{ name: 'MemoryTrust Team' }],
  viewport: 'width=device-width, initial-scale=1.0',
  icons: {
    icon: '/favicon.ico',
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" suppressHydrationWarning>
      <head />
      <body className="bg-slate-50 text-slate-900">
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
