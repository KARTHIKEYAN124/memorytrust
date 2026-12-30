'use client';

import { AlertTriangle, CheckCircle, TrendingDown, TrendingUp, Zap } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import Link from 'next/link';
import { useDashboardMetrics } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Progress } from '@/components/ui/progress';

export default function DashboardPage() {
  const { data: metrics, isLoading, error } = useDashboardMetrics();

  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="max-w-7xl mx-auto p-6">
          <div className="animate-pulse space-y-4">
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="h-24 bg-slate-200 rounded-lg" />
            ))}
          </div>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="max-w-7xl mx-auto p-6">
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <AlertTriangle className="w-12 h-12 text-warning-600 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">Failed to load metrics</h3>
              <p className="text-slate-600">Please try refreshing the page</p>
            </CardBody>
          </Card>
        </div>
      </div>
    );
  }

  const COLORS = ['#0ea5e9', '#10b981', '#f59e0b', '#ef4444'];

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {/* Header */}
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Dashboard</h1>
          <p className="text-slate-600">Review your saved memories and their verification status.</p>
          {!metrics?.totalMemories && (
            <Link className="inline-block mt-4 bg-primary-600 text-white rounded-lg px-5 py-3" href="/memories">
              Add your first memory
            </Link>
          )}
        </div>

        {/* Key Metrics */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
          <MetricCard
            title="Total Memories"
            value={metrics?.totalMemories || 0}
            icon="🧠"
            trend={metrics?.memoryTrend[metrics.memoryTrend.length - 1]?.count}
            prevTrend={metrics?.memoryTrend[metrics.memoryTrend.length - 2]?.count}
          />
          <MetricCard
            title="Active Memories"
            value={metrics?.activeMemories || 0}
            icon="✅"
            trend={metrics?.activeMemories}
            prevTrend={metrics?.totalMemories ? metrics.totalMemories - metrics.quarantinedMemories : 0}
            highlight="success"
          />
          <MetricCard
            title="Conflicts"
            value={metrics?.conflictingMemories || 0}
            icon="⚡"
            trend={metrics?.conflictingMemories}
            prevTrend={0}
            highlight={metrics?.conflictingMemories ? 'danger' : 'success'}
          />
          <MetricCard
            title="Active share"
            value={`${metrics?.systemHealth || 0}%`}
            icon="🏥"
            trend={metrics?.systemHealth}
            prevTrend={80}
            highlight={metrics?.systemHealth && metrics.systemHealth >= 80 ? 'success' : 'warning'}
          />
        </div>

        {/* Charts Grid */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6 mb-8">
          {/* Memory Trend */}
          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle>Memory Trend</CardTitle>
              <CardDescription>Memory activity over the last seven days</CardDescription>
            </CardHeader>
            <CardBody>
              <ResponsiveContainer width="100%" height={300}>
                <LineChart data={metrics?.memoryTrend || []}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="timestamp" stroke="#94a3b8" />
                  <YAxis stroke="#94a3b8" />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#1e293b',
                      border: 'none',
                      borderRadius: '0.5rem',
                      color: '#fff',
                    }}
                  />
                  <Legend />
                  <Line type="monotone" dataKey="count" stroke="#0ea5e9" strokeWidth={2} name="Total" />
                  <Line type="monotone" dataKey="conflicts" stroke="#ef4444" strokeWidth={2} name="Conflicts" />
                  <Line type="monotone" dataKey="quarantined" stroke="#f59e0b" strokeWidth={2} name="Quarantined" />
                </LineChart>
              </ResponsiveContainer>
            </CardBody>
          </Card>

          {/* Status Breakdown */}
          <Card>
            <CardHeader>
              <CardTitle>Status Breakdown</CardTitle>
            </CardHeader>
            <CardBody>
              <ResponsiveContainer width="100%" height={300}>
                <PieChart>
                  <Pie
                    data={metrics?.statusBreakdown || []}
                    dataKey="count"
                    nameKey="status"
                    cx="50%"
                    cy="50%"
                    outerRadius={80}
                    label
                  >
                    {(metrics?.statusBreakdown || []).map((_, index) => (
                      <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip />
                </PieChart>
              </ResponsiveContainer>
            </CardBody>
          </Card>
        </div>

        {/* Trust Score Distribution & Sources */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 mb-8">
          {/* Trust Score Distribution */}
          <Card>
            <CardHeader>
              <CardTitle>Trust Score Distribution</CardTitle>
              <CardDescription>Average: {metrics?.avgTrustScore.toFixed(2) || 0}</CardDescription>
            </CardHeader>
            <CardBody>
              <ResponsiveContainer width="100%" height={300}>
                <BarChart data={metrics?.trustScoreDistribution || []}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="range" stroke="#94a3b8" />
                  <YAxis stroke="#94a3b8" />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#1e293b',
                      border: 'none',
                      borderRadius: '0.5rem',
                      color: '#fff',
                    }}
                  />
                  <Bar dataKey="count" fill="#10b981" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </CardBody>
          </Card>

          {/* Top Sources */}
          <Card>
            <CardHeader>
              <CardTitle>Top Memory Sources</CardTitle>
              <CardDescription>By memory count and trust score</CardDescription>
            </CardHeader>
            <CardBody>
              <div className="space-y-4">
                {(metrics?.sourceDistribution || []).slice(0, 5).map((source, idx) => (
                  <div key={idx} className="space-y-2">
                    <div className="flex justify-between items-center">
                      <span className="text-sm font-medium text-slate-900">{source.source}</span>
                      <span className="text-sm text-slate-600">{source.count} memories</span>
                    </div>
                    <Progress value={source.trustScore} max={100} variant="primary" size="sm" />
                    <div className="flex justify-between text-xs text-slate-500">
                      <span>Trust: {source.trustScore.toFixed(2)}</span>
                      <span>{source.percentage.toFixed(1)}% of total</span>
                    </div>
                  </div>
                ))}
              </div>
            </CardBody>
          </Card>
        </div>

        {/* Recent Activity */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Top Agents */}
          <Card className="lg:col-span-1">
            <CardHeader>
              <CardTitle>Top Agents</CardTitle>
            </CardHeader>
            <CardBody>
              <div className="space-y-4">
                {(metrics?.topAgents || []).slice(0, 5).map((agent) => (
                  <div key={agent.agentId} className="pb-4 border-b border-slate-200 last:border-b-0 last:pb-0">
                    <div className="flex items-center justify-between mb-2">
                      <span className="font-medium text-slate-900 text-sm">{agent.agentName}</span>
                      <Badge variant="primary" size="sm">
                        {agent.memoriesCreated}
                      </Badge>
                    </div>
                    <div className="text-xs text-slate-600 space-y-1">
                      <div className="flex justify-between">
                        <span>Avg Trust:</span>
                        <span>{agent.avgTrustScore.toFixed(2)}</span>
                      </div>
                      <div className="flex justify-between">
                        <span>Conflict Rate:</span>
                        <span>{(agent.conflictRate * 100).toFixed(1)}%</span>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </CardBody>
          </Card>

          {/* Recent Conflicts */}
          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle>Recent Conflicts</CardTitle>
              <div className="mt-2">
                <Link href="/conflicts">
                  <Button variant="ghost" size="sm">
                    View All
                  </Button>
                </Link>
              </div>
            </CardHeader>
            <CardBody>
              <div className="space-y-4">
                {(metrics?.recentConflicts || []).slice(0, 5).map((conflict) => (
                  <div key={conflict.id} className="pb-4 border-b border-slate-200 last:border-b-0 last:pb-0">
                    <div className="flex items-start justify-between mb-2">
                      <div>
                        <p className="font-medium text-slate-900 text-sm">{conflict.conflictType}</p>
                        <p className="text-xs text-slate-600 mt-1">{conflict.description}</p>
                      </div>
                      <Badge
                        variant={
                          conflict.severity === 'critical'
                            ? 'danger'
                            : conflict.severity === 'high'
                              ? 'warning'
                              : conflict.severity === 'medium'
                                ? 'primary'
                                : 'slate'
                        }
                        size="sm"
                      >
                        {conflict.severity}
                      </Badge>
                    </div>
                  </div>
                ))}
              </div>
            </CardBody>
          </Card>
        </div>
      </main>
    </div>
  );
}

function MetricCard({
  title,
  value,
  icon,
  trend,
  prevTrend,
  highlight,
}: {
  title: string;
  value: number | string;
  icon: string;
  trend?: number;
  prevTrend?: number;
  highlight?: 'success' | 'warning' | 'danger';
}) {
  const trendPercent = prevTrend && trend ? ((trend - prevTrend) / prevTrend) * 100 : 0;
  const isPositive = trendPercent >= 0;

  return (
    <Card>
      <CardBody>
        <div className="flex items-start justify-between">
          <div>
            <p className="text-sm font-medium text-slate-600 mb-2">{title}</p>
            <p className="text-3xl font-bold text-slate-900 mb-2">{value}</p>
            {trend !== undefined && prevTrend !== undefined && (
              <div className="flex items-center gap-1">
                {isPositive ? (
                  <TrendingUp size={16} className="text-success-600" />
                ) : (
                  <TrendingDown size={16} className="text-danger-600" />
                )}
                <span className={`text-sm font-medium ${isPositive ? 'text-success-600' : 'text-danger-600'}`}>
                  {Math.abs(trendPercent).toFixed(1)}%
                </span>
              </div>
            )}
          </div>
          <span className="text-4xl">{icon}</span>
        </div>
      </CardBody>
    </Card>
  );
}
