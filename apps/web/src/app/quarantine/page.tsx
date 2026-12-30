'use client';

import { AlertTriangle, CheckCircle, Wrench, XCircle } from 'lucide-react';
import Link from 'next/link';
import { useState } from 'react';
import { useQuarantineDecision, useQuarantinedMemories } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export default function QuarantinePage() {
  const [page, setPage] = useState(1);
  const { data: quarantined, isLoading } = useQuarantinedMemories({ page, limit: 20 });
  const makeDecision = useQuarantineDecision();

  const handleRestore = (memoryId: string) => {
    makeDecision.mutate({
      memoryId,
      decision: 'restore',
      restoreReason: 'Approved by user',
    });
  };

  const handleDelete = (memoryId: string) => {
    if (confirm('Are you sure? This action cannot be undone.')) {
      makeDecision.mutate({
        memoryId,
        decision: 'delete',
        reason: 'User deletion',
      });
    }
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Quarantined Memories</h1>
          <p className="text-slate-600">Review and decide on potentially harmful or inconsistent memories</p>
        </div>

        {!isLoading && quarantined && quarantined.data.length > 0 ? (
          <div className="space-y-4">
            {quarantined.data.map((memory) => (
              <Card key={memory.id} className="border-warning-200 border-l-4">
                <CardBody>
                  <div className="flex items-start justify-between gap-4">
                    <div className="flex-1">
                      <div className="flex items-center gap-2 mb-2">
                        <AlertTriangle size={20} className="text-warning-600" />
                        <span className="font-medium text-slate-900">Quarantined Memory</span>
                        <Badge variant="warning" size="sm">
                          {memory.sourceType}
                        </Badge>
                      </div>
                      <p className="text-slate-900 mb-2 line-clamp-2">{memory.content}</p>
                      <div className="text-sm text-slate-600 space-y-1">
                        <p>
                          <span className="font-medium">Source:</span> {memory.source}
                        </p>
                        <p>
                          <span className="font-medium">Quarantined:</span>{' '}
                          {new Date(memory.updatedAt).toLocaleString()}
                        </p>
                      </div>
                    </div>

                    <div className="flex flex-col gap-2">
                      <Button
                        variant="success"
                        size="sm"
                        onClick={() => handleRestore(memory.id)}
                        disabled={makeDecision.isPending}
                      >
                        <CheckCircle size={16} className="mr-1" />
                        Restore
                      </Button>
                      <Button
                        variant="secondary"
                        size="sm"
                        onClick={() => makeDecision.mutate({ memoryId: memory.id, decision: 'repair' })}
                        disabled={makeDecision.isPending}
                      >
                        <Wrench size={16} className="mr-1" />
                        Repair
                      </Button>
                      <Button
                        variant="danger"
                        size="sm"
                        onClick={() => handleDelete(memory.id)}
                        disabled={makeDecision.isPending}
                      >
                        <XCircle size={16} className="mr-1" />
                        Delete
                      </Button>
                      <Link href={`/memories/${memory.id}`}>
                        <Button variant="outline" size="sm" fullWidth>
                          Details
                        </Button>
                      </Link>
                    </div>
                  </div>
                </CardBody>
              </Card>
            ))}
          </div>
        ) : !isLoading ? (
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <CheckCircle className="w-12 h-12 text-success-600 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">No quarantined memories</h3>
              <p className="text-slate-600">All memories are safe and active</p>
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
