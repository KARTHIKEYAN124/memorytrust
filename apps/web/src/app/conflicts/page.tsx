'use client';

import { useConflicts, useResolveConflict } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import Link from 'next/link';
import { AlertTriangle, ChevronRight } from 'lucide-react';
import { useState } from 'react';
import { MemoryConflict } from '@/types';

export default function ConflictsPage() {
  const [page, setPage] = useState(1);
  const [filterStatus, setFilterStatus] = useState<string | undefined>(undefined);
  const { data: conflicts, isLoading } = useConflicts({
    page,
    limit: 20,
    status: filterStatus,
  });

  const resolve = useResolveConflict();

  const getSeverityColor = (severity: MemoryConflict['severity']) => {
    const colors: Record<MemoryConflict['severity'], 'primary' | 'success' | 'warning' | 'danger'> = {
      low: 'primary',
      medium: 'warning',
      high: 'danger',
      critical: 'danger',
    };
    return colors[severity];
  };

  const handleResolve = async (conflictId: string, decision: 'merge' | 'keep_primary' | 'keep_conflicting') => {
    await resolve.mutateAsync({
      conflictId,
      resolution: decision,
      reason: 'Resolved by user action',
    });
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {/* Header */}
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Memory Conflicts</h1>
          <p className="text-slate-600">Review and resolve conflicting memories</p>
        </div>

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
              {['open', 'resolved', 'dismissed', 'merged'].map((status) => (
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

        {/* Conflicts List */}
        {!isLoading && conflicts && conflicts.data.length > 0 ? (
          <div className="space-y-4">
            {conflicts.data.map((conflict) => (
              <Card key={conflict.id} className="hover:shadow-md transition-shadow">
                <CardBody>
                  <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
                    <div className="flex-1">
                      <div className="flex items-center gap-2 mb-2">
                        <Badge variant={getSeverityColor(conflict.severity)} size="sm">
                          {conflict.severity.toUpperCase()}
                        </Badge>
                        <Badge
                          variant={
                            conflict.status === 'open'
                              ? 'danger'
                              : conflict.status === 'resolved'
                                ? 'success'
                                : 'slate'
                          }
                          size="sm"
                        >
                          {conflict.status}
                        </Badge>
                      </div>

                      <p className="text-slate-900 font-medium mb-1 capitalize">{conflict.conflictType}</p>
                      <p className="text-sm text-slate-600 mb-2">{conflict.description}</p>

                      {conflict.suggestedResolution && (
                        <p className="text-sm bg-primary-50 p-2 rounded border border-primary-200 text-primary-700">
                          <span className="font-medium">Suggested:</span> {conflict.suggestedResolution}
                        </p>
                      )}
                    </div>

                    <div className="flex gap-2">
                      <Link href={`/memories/${conflict.primaryMemoryId}`}>
                        <Button variant="outline" size="sm">
                          View Memory
                        </Button>
                      </Link>
                      <Button variant="primary" size="sm">
                        <ChevronRight size={16} />
                      </Button>
                    </div>
                  </div>
                </CardBody>
              </Card>
            ))}
          </div>
        ) : !isLoading ? (
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <AlertTriangle className="w-12 h-12 text-slate-400 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">No conflicts</h3>
              <p className="text-slate-600">Great! All memories are consistent</p>
            </CardBody>
          </Card>
        ) : (
          <div className="space-y-4">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="h-24 bg-slate-200 rounded-lg animate-pulse" />
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
