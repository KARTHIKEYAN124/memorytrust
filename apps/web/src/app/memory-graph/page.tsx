'use client';

import { AlertTriangle } from 'lucide-react';
import { useState } from 'react';
import { useKnowledgeGraph } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';

export default function MemoryGraphPage() {
  const [search, setSearch] = useState('');
  const { data: graph, isLoading, refetch } = useKnowledgeGraph();

  const nodeTypes = {
    memory: { icon: '🧠', color: '#0ea5e9' },
    entity: { icon: '👤', color: '#10b981' },
    concept: { icon: '💡', color: '#f59e0b' },
    agent: { icon: '🤖', color: '#8b5cf6' },
    source: { icon: '📚', color: '#ec4899' },
  };

  const edgeTypes = {
    references: 'references',
    conflicts_with: 'conflicts',
    created_by: 'created by',
    related_to: 'related to',
    supersedes: 'supersedes',
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Knowledge Graph</h1>
          <p className="text-slate-600">Visualize relationships between memories, entities, and concepts</p>
        </div>

        {/* Controls */}
        <Card className="mb-6">
          <CardBody>
            <div className="flex flex-col sm:flex-row gap-4 items-end">
              <div className="flex-1">
                <label className="text-sm font-medium text-slate-700 mb-2 block">Filter memories</label>
                <Input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search the graph" />
              </div>
              <Button variant="primary" onClick={() => refetch()}>
                Refresh Graph
              </Button>
            </div>
          </CardBody>
        </Card>

        {/* Graph Container */}
        <Card className="mb-6">
          <CardBody>
            {!isLoading && graph ? (
              <div className="space-y-4">
                {!graph.edges.length && (
                  <a className="text-primary-700" href="/memories">
                    Add your first memory to build the graph
                  </a>
                )}
                {graph.nodes
                  .filter((n) => n.type === 'source')
                  .map((n) => (
                    <div key={n.id} className="flex items-center gap-6">
                      <strong className="rounded-lg p-3 bg-primary-100 break-all">{n.label}</strong>
                      <ul className="border-l-2 border-primary-300 flex-1">
                        {graph.edges
                          .filter((e) => e.source === n.id)
                          .map((e) => graph.nodes.find((m) => m.id === e.target))
                          .map(
                            (m) =>
                              m &&
                              m.label.toLowerCase().includes(search.toLowerCase()) && (
                                <li key={m.id} className="flex items-center py-2">
                                  <span className="w-6 border-t-2 border-primary-300" />
                                  <a
                                    className="bg-slate-100 hover:bg-primary-100 p-3 rounded-lg break-all"
                                    href={'/memories/' + m.id}
                                  >
                                    {m.label}
                                  </a>
                                </li>
                              )
                          )}
                      </ul>
                    </div>
                  ))}
              </div>
            ) : (
              <div className="w-full h-full flex items-center justify-center">
                <div className="animate-pulse">
                  <p className="text-slate-600">Loading knowledge graph...</p>
                </div>
              </div>
            )}
          </CardBody>
        </Card>

        {/* Stats and Legend */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Statistics */}
          <Card>
            <CardHeader>
              <CardTitle>Graph Statistics</CardTitle>
            </CardHeader>
            <CardBody>
              <div className="space-y-3">
                <div className="flex justify-between">
                  <span className="text-slate-600">Total Nodes</span>
                  <span className="font-semibold text-slate-900">{graph?.nodes.length || 0}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-600">Total Edges</span>
                  <span className="font-semibold text-slate-900">{graph?.edges.length || 0}</span>
                </div>
                {graph?.nodes && (
                  <>
                    {Object.entries(nodeTypes).map(([type, { icon }]) => {
                      const count = graph.nodes.filter((n) => n.type === type).length;
                      return (
                        <div key={type} className="flex justify-between">
                          <span className="text-slate-600">
                            <span className="mr-2">{icon}</span>
                            {type}
                          </span>
                          <span className="font-semibold text-slate-900">{count}</span>
                        </div>
                      );
                    })}
                  </>
                )}
              </div>
            </CardBody>
          </Card>

          {/* Legend */}
          <Card>
            <CardHeader>
              <CardTitle>Edge Types</CardTitle>
            </CardHeader>
            <CardBody>
              <div className="space-y-2">
                {Object.entries(edgeTypes).map(([key, label]) => (
                  <div key={key} className="flex items-center gap-3">
                    <div className="w-8 h-0.5 bg-slate-400"></div>
                    <span className="text-sm text-slate-600 capitalize">{label}</span>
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
