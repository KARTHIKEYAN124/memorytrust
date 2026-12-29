'use client';

import Link from 'next/link';
import { useAuth } from '@/lib/auth-context';
import { Button } from '@/components/ui/button';
import { Card, CardBody } from '@/components/ui/card';
import { useEffect } from 'react';
import { useRouter } from 'next/navigation';
import { ArrowRight, Shield, Zap, TrendingUp, Users } from 'lucide-react';

export default function HomePage() {
  const { isAuthenticated, isLoading } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (!isLoading && isAuthenticated) {
      router.push('/dashboard');
    }
  }, [isAuthenticated, isLoading, router]);

  if (isLoading) {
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
            <Link href="/auth/login">
              <Button variant="ghost">Sign In</Button>
            </Link>
            <Link href="/auth/register">
              <Button variant="primary">Get Started</Button>
            </Link>
          </div>
        </div>
      </nav>

      {/* Hero Section */}
      <div className="pt-32 pb-20 max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="text-center mb-16">
          <div className="inline-block mb-4">
            <span className="px-4 py-2 bg-primary-100 text-primary-700 rounded-full text-sm font-semibold">
              🚀 Self-Repairing Memory Infrastructure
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
            MemoryTrust provides provenance-aware, temporally consistent, and self-repairing memory governance.
            Detect poisoning, resolve contradictions, and maintain trust in your AI systems.
          </p>
          <div className="flex flex-col sm:flex-row gap-4 justify-center">
            <Link href="/auth/register">
              <Button variant="primary" size="lg">
                Start Free
                <ArrowRight size={20} className="ml-2" />
              </Button>
            </Link>
            <Button variant="outline" size="lg">
              Learn More
            </Button>
          </div>
        </div>

        {/* Feature Cards */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 mb-20">
          <FeatureCard
            icon={<Shield size={24} className="text-primary-600" />}
            title="Memory Protection"
            description="Detect and prevent memory poisoning with advanced threat detection"
          />
          <FeatureCard
            icon={<Zap size={24} className="text-warning-600" />}
            title="Conflict Resolution"
            description="Automatically identify and resolve contradictions between memories"
          />
          <FeatureCard
            icon={<TrendingUp size={24} className="text-success-600" />}
            title="Trust Scoring"
            description="Measure and track the trustworthiness of each memory over time"
          />
          <FeatureCard
            icon={<Users size={24} className="text-primary-600" />}
            title="Multi-Agent Support"
            description="Manage memories across multiple AI agents with full isolation"
          />
        </div>

        {/* Key Benefits */}
        <div className="bg-white rounded-2xl border border-slate-200 p-12 mb-20">
          <h2 className="text-3xl font-bold text-slate-900 mb-12 text-center">Why MemoryTrust?</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
            <BenefitItem
              title="Provenance-Aware"
              description="Every memory maintains complete chain of custody and source verification"
            />
            <BenefitItem
              title="Temporally Consistent"
              description="Time-dependent information is explicitly managed and validated"
            />
            <BenefitItem
              title="Self-Repairing"
              description="Automatic repair workflows fix issues without manual intervention"
            />
            <BenefitItem
              title="Auditability"
              description="All operations are traceable and reversible for compliance"
            />
            <BenefitItem
              title="Real-time Monitoring"
              description="Live dashboards show system health, conflicts, and security alerts"
            />
            <BenefitItem
              title="Production-Ready"
              description="Enterprise-grade infrastructure with security and scalability"
            />
          </div>
        </div>

        {/* Technology Stack */}
        <div className="mb-20">
          <h2 className="text-3xl font-bold text-slate-900 mb-12 text-center">Built on Modern Tech</h2>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
            {['Next.js', 'React', 'TypeScript', 'Spring Boot', 'PostgreSQL', 'Redis', 'Kafka', 'Neo4j'].map(
              (tech) => (
                <Card key={tech} className="text-center">
                  <CardBody>
                    <p className="font-semibold text-slate-900">{tech}</p>
                  </CardBody>
                </Card>
              )
            )}
          </div>
        </div>

        {/* CTA Section */}
        <div className="bg-gradient-to-r from-primary-600 to-primary-700 rounded-2xl p-12 text-center text-white">
          <h2 className="text-3xl font-bold mb-4">Ready to Secure Your Memory?</h2>
          <p className="text-primary-100 mb-8 max-w-xl mx-auto">
            Join organizations using MemoryTrust to build reliable, secure AI systems
          </p>
          <Link href="/auth/register">
            <Button variant="outline" size="lg" className="bg-white text-primary-600 hover:bg-primary-50">
              Get Started Free
            </Button>
          </Link>
        </div>
      </div>

      {/* Footer */}
      <footer className="border-t border-slate-200 bg-white mt-20">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-12">
          <div className="grid grid-cols-1 md:grid-cols-4 gap-8 mb-8">
            <div>
              <p className="font-bold text-slate-900 mb-4">MemoryTrust</p>
              <p className="text-sm text-slate-600">
                Secure AI memory infrastructure for long-horizon agents
              </p>
            </div>
            <div>
              <p className="font-semibold text-slate-900 mb-4">Product</p>
              <ul className="space-y-2 text-sm text-slate-600">
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Features
                  </Link>
                </li>
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Pricing
                  </Link>
                </li>
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Security
                  </Link>
                </li>
              </ul>
            </div>
            <div>
              <p className="font-semibold text-slate-900 mb-4">Docs</p>
              <ul className="space-y-2 text-sm text-slate-600">
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    API Reference
                  </Link>
                </li>
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Guide
                  </Link>
                </li>
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Examples
                  </Link>
                </li>
              </ul>
            </div>
            <div>
              <p className="font-semibold text-slate-900 mb-4">Legal</p>
              <ul className="space-y-2 text-sm text-slate-600">
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Privacy
                  </Link>
                </li>
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Terms
                  </Link>
                </li>
                <li>
                  <Link href="#" className="hover:text-primary-600">
                    Security
                  </Link>
                </li>
              </ul>
            </div>
          </div>
          <div className="border-t border-slate-200 pt-8 text-center text-sm text-slate-600">
            <p>&copy; 2024 MemoryTrust. All rights reserved.</p>
          </div>
        </div>
      </footer>
    </div>
  );
}

function FeatureCard({
  icon,
  title,
  description,
}: {
  icon: React.ReactNode;
  title: string;
  description: string;
}) {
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

function BenefitItem({ title, description }: { title: string; description: string }) {
  return (
    <div>
      <h3 className="font-semibold text-slate-900 mb-2">{title}</h3>
      <p className="text-slate-600">{description}</p>
    </div>
  );
}
