'use client';

import { ArrowRight, Shield, TrendingUp, Users, Zap } from 'lucide-react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useEffect, useState } from 'react';
import { Button } from '@/components/ui/button';
import { Card, CardBody } from '@/components/ui/card';
import { useAuth } from '@/lib/auth-context';

const demoOnly = process.env.NEXT_PUBLIC_DEMO_ONLY === 'true';

export default function HomePage() {
  const { isAuthenticated, isLoading } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (!isLoading && isAuthenticated) {
      router.push('/dashboard');
    }
  }, [isAuthenticated, isLoading, router]);

  if (isLoading && !demoOnly) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-primary-50 to-primary-100 flex items-center justify-center">
        <div className="text-center">
          <div className="inline-flex items-center justify-center w-16 h-16 bg-primary-600 rounded-2xl mb-4 animate-pulse">
            <span className="text-white text-3xl font-bold">MT</span>
          </div>
          <p className="text-slate-600">Loading...</p>
        </div>
      </div>
    );
  }

  if (isAuthenticated) {
    return null; // Will redirect to dashboard
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-primary-50 via-white to-primary-100">
      {/* Navigation */}
      <nav className="fixed top-0 w-full bg-white/80 backdrop-blur-md border-b border-slate-200 z-50">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-4 flex justify-between items-center">
          <div className="flex items-center gap-2">
            <div className="w-8 h-8 bg-gradient-to-br from-primary-600 to-primary-700 rounded-lg flex items-center justify-center">
              <span className="text-white font-bold text-sm">MT</span>
            </div>
            <span className="font-bold text-slate-900">MemoryTrust</span>
          </div>
          <div className="flex items-center gap-4">
            {!demoOnly && (
              <Link href="/auth/login">
                <Button variant="ghost">Sign In</Button>
              </Link>
            )}
            <Link href={demoOnly ? '#demo' : '/auth/register'}>
              <Button variant="primary">{demoOnly ? 'Try demo' : 'Get Started'}</Button>
            </Link>
          </div>
        </div>
      </nav>

      {/* Hero Section */}
      <div className="pt-32 pb-20 max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="text-center mb-16">
          <div className="inline-block mb-4">
            <span className="px-4 py-2 bg-primary-100 text-primary-700 rounded-full text-sm font-semibold">
              🚀 Memory management for AI agents
            </span>
          </div>
          <h1 className="text-5xl md:text-6xl font-bold text-slate-900 mb-6">
            Secure Memory for
            <span className="text-transparent bg-clip-text bg-gradient-to-r from-primary-600 to-primary-700">
              {' '}
              Long-Horizon AI Agents
            </span>
          </h1>
          <p className="text-xl text-slate-600 mb-8 max-w-2xl mx-auto">
            Keep track of what your agents remember and where each entry came from. Save memories, review conflicting
            values, and quarantine entries for investigation.
          </p>
          <div className="flex flex-col sm:flex-row gap-4 justify-center">
            <Link href={demoOnly ? '#demo' : '/auth/register'}>
              <Button variant="primary" size="lg">
                {demoOnly ? 'Try demo' : 'Start Free'}
                <ArrowRight size={20} className="ml-2" />
              </Button>
            </Link>
            <a href="#features" className="px-6 py-3 font-semibold text-primary-700">
              Learn More
            </a>
          </div>
        </div>

        {/* Feature Cards */}
        <div id="features" className="scroll-mt-24 grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 mb-20">
          <FeatureCard
            icon={<Shield size={24} className="text-primary-600" />}
            title="Memory Protection"
            description="Quarantine entries and review each incident before restoring a memory"
          />
          <FeatureCard
            icon={<Zap size={24} className="text-warning-600" />}
            title="Conflict Resolution"
            description="Compare different values for the same key and choose which one to keep"
          />
          <FeatureCard
            icon={<TrendingUp size={24} className="text-success-600" />}
            title="Version History"
            description="Trace edits to each entry and inspect previous versions"
          />
          <FeatureCard
            icon={<Users size={24} className="text-primary-600" />}
            title="Multi-Agent Support"
            description="Organize memories by agent and explore the links in your graph"
          />
        </div>

        {demoOnly ? (
          <MemoryDemo />
        ) : (
          <div className="bg-gradient-to-r from-primary-600 to-primary-700 rounded-2xl p-12 text-center text-white">
            <h2 className="text-3xl font-bold mb-4">Ready to Secure Your Memory?</h2>
            <p className="text-primary-100 mb-8 max-w-xl mx-auto">
              Create a private workspace for your memories and agents.
            </p>
            <Link href={demoOnly ? '#demo' : '/auth/register'}>
              <Button variant="outline" size="lg" className="bg-white text-primary-600 hover:bg-primary-50">
                Get Started Free
              </Button>
            </Link>
          </div>
        )}
      </div>

      {/* Footer */}
      {!demoOnly && (
        <footer className="py-8 text-center text-slate-600">
          MemoryTrust · <Link href="/auth/login">Sign In</Link>
        </footer>
      )}
    </div>
  );
}

function FeatureCard({ icon, title, description }: { icon: React.ReactNode; title: string; description: string }) {
  return (
    <Card className="hover:shadow-lg transition-shadow">
      <CardBody>
        <div className="mb-4">{icon}</div>
        <h3 className="font-semibold text-slate-900 mb-2">{title}</h3>
        <p className="text-sm text-slate-600">{description}</p>
      </CardBody>
    </Card>
  );
}

function MemoryDemo() {
  const [items, setItems] = useState([
    { text: 'Send weekly summaries on Monday', held: false },
    { text: 'Use the old shipping address', held: true },
  ]);
  return (
    <section id="demo" className="scroll-mt-24 rounded-2xl bg-white border border-slate-200 p-6 md:p-12">
      <h2 className="text-3xl font-bold mb-4">Memory review demo</h2>
      <p>Changes disappear on reload. Accounts and automated security checks are offline.</p>
      <form
        className="flex gap-3 my-5"
        onSubmit={(event) => {
          event.preventDefault();
          const form = event.currentTarget;
          const text = String(new FormData(form).get('memory') ?? '').trim();
          if (text) setItems((previous) => [{ text, held: false }, ...previous]);
          form.reset();
        }}
      >
        <input
          name="memory"
          className="border rounded-lg p-2 min-w-0 flex-1"
          aria-label="Sample memory"
          placeholder="Add a sample memory"
          required
          maxLength={200}
        />
        <Button type="submit">Add</Button>
      </form>
      <ul aria-live="polite">
        {items.map((item, index) => (
          <li key={index} className="border-t py-4 flex flex-wrap items-center gap-3">
            <span className="flex-1 min-w-0 break-words">
              {item.held ? 'Quarantined' : 'Active'} - {item.text}
            </span>
            <Button
              onClick={() =>
                setItems((previous) =>
                  previous.map((entry, i) => (i === index ? { ...entry, held: !entry.held } : entry))
                )
              }
            >
              {item.held ? 'Restore' : 'Quarantine'}
            </Button>
          </li>
        ))}
      </ul>
    </section>
  );
}
