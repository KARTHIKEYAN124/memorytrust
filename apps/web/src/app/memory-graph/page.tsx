'use client';

import { useState } from 'react';
import { useKnowledgeGraph } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { AlertTriangle } from 'lucide-react';

export default function MemoryGraphPage() {
  const [params, setParams] = useState({ depth: 2 });
  const { data: graph, isLoading } = useKnowledgeGraph(params);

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
                <label className="text-sm font-medium text-slate-700 mb-2 block">Graph Depth</label>
                <select
                  value={params.depth}
                  onChange={(e) => setParams({ ...params, depth: parseInt(e.target.value) })}
                  className="w-full px-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                >
                  <option value={1}>1 level</option>
                  <option value={2}>2 levels</option>
                  <option value={3}>3 levels</option>
                </select>
              </div>
              <Button variant="primary">Refresh Graph</Button>
            </div>
          </CardBody>
        </Card>

        {/* Graph Container */}
        <Card className="mb-6 h-96 md:h-screen">
          <CardBody>
            {!isLoading && graph ? (
              <div className="relative w-full h-full bg-slate-50 rounded border border-slate-200 flex items-center justify-center">
                {/* Placeholder for React Flow visualization */}
                <div className="text-center">
                  <p className="text-slate-600 mb-4">
                    Interactive graph visualization - {graph.nodes.length} nodes, {graph.edges.length} edges
                  </p>
                  <div className="inline-block">
                    {Object.entries(nodeTypes).map(([type, { icon }]) => (
                      <span key={type} className="mr-4 inline-flex items-center gap-1">
                        <span>{icon}</span>
                        <span className="text-xs text-slate-600 capitalize">{type}</span>
                      </span>
                    ))}
                  </div>
                  <p className="text-xs text-slate-500 mt-4">
                    Graph rendering engine initialized. Ready for interactive visualization.
                  </p>
                </div>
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
