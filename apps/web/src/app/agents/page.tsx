'use client';

import { useState } from 'react';
import { useAgents, useCreateAgent } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import Link from 'next/link';
import { Plus, AlertTriangle } from 'lucide-react';

export default function AgentsPage() {
  const [page, setPage] = useState(1);
  const [filterStatus, setFilterStatus] = useState<string | undefined>(undefined);
  const [showNewAgentForm, setShowNewAgentForm] = useState(false);
  const { data: agents, isLoading } = useAgents({ page, limit: 20, status: filterStatus });
  const createAgent = useCreateAgent();

  const getStatusBadge = (status: string) => {
    const variants: Record<string, 'primary' | 'success' | 'warning' | 'danger' | 'slate'> = {
      active: 'success',
      inactive: 'slate',
      suspended: 'danger',
    };
    return variants[status] || 'slate';
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="flex items-center justify-between mb-8">
          <div>
            <h1 className="text-3xl font-bold text-slate-900 mb-2">AI Agents</h1>
            <p className="text-slate-600">Manage and monitor AI agents connected to MemoryTrust</p>
          </div>
          <Button variant="primary" onClick={() => setShowNewAgentForm(!showNewAgentForm)}>
            <Plus size={18} className="mr-2" />
            New Agent
          </Button>
        </div>

        {/* New Agent Form */}
        {showNewAgentForm && (
          <Card className="mb-6">
            <CardHeader>
              <CardTitle>Register New Agent</CardTitle>
            </CardHeader>
            <CardBody>
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  // Handle form submission
                  setShowNewAgentForm(false);
                }}
                className="space-y-4"
              >
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <input
                    type="text"
                    placeholder="Agent Name"
                    className="px-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                  />
                  <input
                    type="text"
                    placeholder="Description"
                    className="px-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                  />
                </div>
                <div className="flex gap-2">
                  <Button variant="primary" type="submit">
                    Create Agent
                  </Button>
                  <Button
                    variant="secondary"
                    type="button"
                    onClick={() => setShowNewAgentForm(false)}
                  >
                    Cancel
                  </Button>
                </div>
              </form>
            </CardBody>
          </Card>
        )}

        {/* Filter */}
        <Card className="mb-6">
          <CardBody>
            <div className="flex flex-wrap gap-2">
              <Button
                variant={!filterStatus ? 'primary' : 'secondary'}
                size="sm"
                onClick={() => setFilterStatus(undefined)}
              >
                All
              </Button>
              {['active', 'inactive', 'suspended'].map((status) => (
                <Button
                  key={status}
                  variant={filterStatus === status ? 'primary' : 'secondary'}
                  size="sm"
                  onClick={() => {
                    setFilterStatus(status);
                    setPage(1);
                  }}
                >
                  {status.charAt(0).toUpperCase() + status.slice(1)}
                </Button>
              ))}
            </div>
          </CardBody>
        </Card>

        {/* Agents Grid */}
        {!isLoading && agents && agents.data.length > 0 ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {agents.data.map((agent) => (
              <Card key={agent.id} className="hover:shadow-md transition-shadow">
                <CardBody>
                  <div className="flex items-start justify-between mb-4">
                    <div>
                      <h3 className="font-semibold text-slate-900">{agent.name}</h3>
                      <Badge variant={getStatusBadge(agent.status)} size="sm" className="mt-2">
                        {agent.status}
                      </Badge>
                    </div>
                  </div>

                  {agent.description && (
                    <p className="text-sm text-slate-600 mb-4">{agent.description}</p>
                  )}

                  <div className="space-y-2 mb-4 text-sm">
                    <div className="flex justify-between">
                      <span className="text-slate-600">Memories Created</span>
                      <span className="font-semibold text-slate-900">{agent.memoriesCount}</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-slate-600">Avg Trust Score</span>
                      <span className="font-semibold text-slate-900">
                        {agent.avgTrustScore.toFixed(2)}
                      </span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-slate-600">Last Activity</span>
                      <span className="text-xs text-slate-600">
                        {new Date(agent.lastActivity).toLocaleDateString()}
                      </span>
                    </div>
                  </div>

                  <div className="pt-4 border-t border-slate-200 space-y-2">
                    <Link href={`/agents/${agent.id}`}>
                      <Button variant="outline" size="sm" fullWidth>
                        Details
                      </Button>
                    </Link>
                    <Button variant="secondary" size="sm" fullWidth>
                      Manage
                    </Button>
                  </div>
                </CardBody>
              </Card>
            ))}
          </div>
        ) : !isLoading ? (
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <AlertTriangle className="w-12 h-12 text-slate-400 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">No agents</h3>
              <p className="text-slate-600">Get started by registering a new AI agent</p>
            </CardBody>
          </Card>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="h-64 bg-slate-200 rounded-lg animate-pulse" />
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
