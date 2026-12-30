'use client';

import { AlertTriangle, CheckCircle, ChevronLeft, FileText } from 'lucide-react';
import Link from 'next/link';
import { useParams, useRouter } from 'next/navigation';
import { useDeleteMemory, useMemory, useStartRepair, useUpdateMemory } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Progress } from '@/components/ui/progress';
import { Memory } from '@/types';

export default function MemoryDetailPage() {
  const params = useParams();
  const router = useRouter();
  const id = params?.id as string;
  const update = useUpdateMemory(id),
    remove = useDeleteMemory(),
    repair = useStartRepair();
  const { data: memory, isLoading, error } = useMemory(id);

  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
          <div className="animate-pulse space-y-4">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="h-24 bg-slate-200 rounded-lg" />
            ))}
          </div>
        </div>
      </div>
    );
  }

  if (error || !memory) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <AlertTriangle className="w-12 h-12 text-warning-600 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">Memory not found</h3>
              <p className="text-slate-600 mb-6">The memory you&apos;re looking for doesn&apos;t exist</p>
              <Link href="/memories">
                <Button variant="primary">Back to Memories</Button>
              </Link>
            </CardBody>
          </Card>
        </div>
      </div>
    );
  }

  const getTrustScoreBadge = (score: number) => {
    if (score >= 0.8) return { variant: 'success' as const, label: 'High Trust' };
    if (score >= 0.5) return { variant: 'primary' as const, label: 'Medium Trust' };
    if (score >= 0.3) return { variant: 'warning' as const, label: 'Low Trust' };
    return { variant: 'danger' as const, label: 'Untrusted' };
  };

  const getStatusBadge = (status: Memory['status']) => {
    const statusConfig: Record<Memory['status'], { variant: 'primary' | 'success' | 'warning' | 'danger' | 'slate' }> =
      {
        active: { variant: 'success' },
        contested: { variant: 'warning' },
        quarantined: { variant: 'danger' },
        superseded: { variant: 'slate' },
        expired: { variant: 'slate' },
        repair_pending: { variant: 'primary' },
        deletion_pending: { variant: 'danger' },
        deleted: { variant: 'slate' },
      };
    return statusConfig[status] || { variant: 'slate' as const };
  };

  const trustBadge = getTrustScoreBadge(memory.trustScore);
  const statusBadge = getStatusBadge(memory.status);

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {/* Header */}
        <div className="mb-8">
          <Link
            href="/memories"
            className="inline-flex items-center gap-2 text-primary-600 hover:text-primary-700 mb-4"
          >
            <ChevronLeft size={20} />
            Back to Memories
          </Link>
          <div className="flex items-start justify-between gap-4">
            <div className="flex-1">
              <h1 className="text-3xl font-bold text-slate-900 mb-2">Memory Details</h1>
              <div className="flex items-center gap-2 flex-wrap">
                <Badge variant={statusBadge.variant}>{memory.status}</Badge>
                <Badge variant={trustBadge.variant}>{trustBadge.label}</Badge>
              </div>
            </div>
            <div className="flex gap-2">
              <Button
                variant="secondary"
                disabled={update.isPending}
                onClick={() => update.mutate({ status: memory.status === 'quarantined' ? 'active' : 'quarantined' })}
              >
                {memory.status === 'quarantined' ? 'Restore' : 'Quarantine'}
              </Button>
              <Button
                variant="danger"
                onClick={() => {
                  if (confirm('Permanently delete this memory?'))
                    remove.mutate(id, { onSuccess: () => router.push('/memories') });
                }}
              >
                Delete
              </Button>
              {(update.isError || remove.isError || repair.isError) && (
                <p role="alert">Action failed. Refresh and try again.</p>
              )}
            </div>
          </div>
        </div>

        {/* Main Content */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Content Card */}
          <div className="lg:col-span-2 space-y-6">
            {/* Memory Content */}
            <Card>
              <CardHeader>
                <CardTitle>Memory Content</CardTitle>
              </CardHeader>
              <CardBody>
                <div className="bg-slate-50 p-4 rounded-lg border border-slate-200">
                  <p className="text-slate-900 whitespace-pre-wrap">{memory.content}</p>
                </div>
              </CardBody>
            </Card>

            {/* Metadata */}
            <Card>
              <CardHeader>
                <CardTitle>Metadata</CardTitle>
              </CardHeader>
              <CardBody>
                <div className="space-y-4">
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Source</p>
                      <p className="text-sm text-slate-900 font-medium">{memory.source}</p>
                    </div>
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Source Type</p>
                      <p className="text-sm text-slate-900 font-medium capitalize">{memory.sourceType}</p>
                    </div>
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Created</p>
                      <p className="text-sm text-slate-900">{new Date(memory.createdAt).toLocaleString()}</p>
                    </div>
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Updated</p>
                      <p className="text-sm text-slate-900">{new Date(memory.updatedAt).toLocaleString()}</p>
                    </div>
                    {memory.expiresAt && (
                      <div className="col-span-2">
                        <p className="text-xs font-medium text-slate-600 mb-1">Expires</p>
                        <p className="text-sm text-slate-900">{new Date(memory.expiresAt).toLocaleString()}</p>
                      </div>
                    )}
                  </div>
                  {memory.tags.length > 0 && (
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-2">Tags</p>
                      <div className="flex flex-wrap gap-2">
                        {memory.tags.map((tag) => (
                          <Badge key={tag} variant="slate" size="sm">
                            {tag}
                          </Badge>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              </CardBody>
            </Card>

            {/* Versions */}
            {memory.versions && memory.versions.length > 0 && (
              <Card>
                <CardHeader>
                  <CardTitle>Version History</CardTitle>
                  <CardDescription>{memory.versions.length} versions</CardDescription>
                </CardHeader>
                <CardBody>
                  <div className="space-y-3">
                    {memory.versions.map((version, idx) => (
                      <div key={version.id} className="pb-3 border-b border-slate-200 last:border-b-0 last:pb-0">
                        <div className="flex items-center justify-between mb-2">
                          <div>
                            <p className="text-sm font-medium text-slate-900">v{version.version}</p>
                            <p className="text-xs text-slate-600">{new Date(version.createdAt).toLocaleString()}</p>
                          </div>
                          <p className="text-xs text-slate-600">By {version.createdBy}</p>
                        </div>
                        {version.changeReason && (
                          <p className="text-xs text-slate-600 italic">{version.changeReason}</p>
                        )}
                      </div>
                    ))}
                  </div>
                </CardBody>
              </Card>
            )}

            {/* Conflicts */}
            {memory.conflicts && memory.conflicts.length > 0 && (
              <Card>
                <CardHeader>
                  <CardTitle>Related Conflicts</CardTitle>
                  <CardDescription>{memory.conflicts.length} conflicts detected</CardDescription>
                </CardHeader>
                <CardBody>
                  <div className="space-y-3">
                    {memory.conflicts.map((conflict) => (
                      <div key={conflict.id} className="pb-3 border-b border-slate-200 last:border-b-0 last:pb-0">
                        <div className="flex items-start justify-between gap-2 mb-1">
                          <p className="text-sm font-medium text-slate-900 capitalize">{conflict.conflictType}</p>
                          <Badge
                            variant={
                              conflict.severity === 'critical'
                                ? 'danger'
                                : conflict.severity === 'high'
                                  ? 'warning'
                                  : 'primary'
                            }
                            size="sm"
                          >
                            {conflict.severity}
                          </Badge>
                        </div>
                        <p className="text-xs text-slate-600">{conflict.description}</p>
                        <div className="mt-2">
                          <Link href={`/conflicts?id=${conflict.id}`}>
                            <Button variant="ghost" size="sm">
                              Review Conflict
                            </Button>
                          </Link>
                        </div>
                      </div>
                    ))}
                  </div>
                </CardBody>
              </Card>
            )}
          </div>

          {/* Right Sidebar */}
          <div className="space-y-6">
            {/* Trust Score */}
            <Card>
              <CardHeader>
                <CardTitle>Trust Score</CardTitle>
              </CardHeader>
              <CardBody>
                <div className="text-center mb-4">
                  <p className="text-4xl font-bold text-primary-600">{(memory.trustScore * 100).toFixed(0)}%</p>
                </div>
                <Progress value={memory.trustScore * 100} max={100} variant="primary" size="md" />
                <p className="text-xs text-slate-600 mt-3 text-center">
                  Confidence: {(memory.confidenceScore * 100).toFixed(0)}%
                </p>
              </CardBody>
            </Card>

            {/* Provenance */}
            <Card>
              <CardHeader>
                <CardTitle>Provenance</CardTitle>
              </CardHeader>
              <CardBody>
                <div className="space-y-3">
                  <div>
                    <p className="text-xs font-medium text-slate-600 mb-1">Verification Status</p>
                    <div className="flex items-center gap-2">
                      {memory.provenance.verificationStatus === 'verified' ? (
                        <CheckCircle size={16} className="text-success-600" />
                      ) : (
                        <AlertTriangle size={16} className="text-warning-600" />
                      )}
                      <span className="text-sm font-medium text-slate-900 capitalize">
                        {memory.provenance.verificationStatus}
                      </span>
                    </div>
                  </div>
                  {memory.provenance.verificationMethod && (
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Verification Method</p>
                      <p className="text-sm text-slate-900">{memory.provenance.verificationMethod}</p>
                    </div>
                  )}
                  <div>
                    <p className="text-xs font-medium text-slate-600 mb-2">Chain of Custody</p>
                    <div className="space-y-2">
                      {memory.provenance.chainOfCustody.map((entry, idx) => (
                        <div key={idx} className="text-xs text-slate-600 pl-3 border-l-2 border-primary-300">
                          <p className="font-medium">
                            {entry.actor} - {entry.action}
                          </p>
                          <p className="text-slate-500">{new Date(entry.timestamp).toLocaleString()}</p>
                          {entry.details && <p className="text-slate-500 italic">{entry.details}</p>}
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </CardBody>
            </Card>

            {/* Repair Info */}
            {memory.repairInfo && (
              <Card>
                <CardHeader>
                  <CardTitle>Repair Status</CardTitle>
                </CardHeader>
                <CardBody>
                  <div className="space-y-3">
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Status</p>
                      <Badge
                        variant={
                          memory.repairInfo.status === 'completed'
                            ? 'success'
                            : memory.repairInfo.status === 'failed'
                              ? 'danger'
                              : 'primary'
                        }
                      >
                        {memory.repairInfo.status}
                      </Badge>
                    </div>
                    <div>
                      <p className="text-xs font-medium text-slate-600 mb-1">Strategy</p>
                      <p className="text-sm text-slate-900 capitalize">{memory.repairInfo.strategy}</p>
                    </div>
                    {memory.repairInfo.result && (
                      <div>
                        <p className="text-xs font-medium text-slate-600 mb-1">Result</p>
                        <p className="text-sm text-slate-900">{memory.repairInfo.result}</p>
                      </div>
                    )}
                  </div>
                </CardBody>
              </Card>
            )}

            {/* Actions */}
            <Card>
              <CardBody className="space-y-2">
                {memory.status === 'active' && (
                  <Button
                    variant="outline"
                    fullWidth
                    disabled={update.isPending}
                    onClick={() =>
                      update.mutate({
                        provenance: {
                          ...memory.provenance,
                          verificationStatus: memory.trustScore === 1 ? 'unverified' : 'verified',
                        },
                      })
                    }
                  >
                    {memory.trustScore === 1 ? 'Undo verification' : 'Mark verified'}
                  </Button>
                )}
                <p className="text-sm text-slate-600">Trust reflects your review. Editing resets verification.</p>
                <Button
                  variant="primary"
                  fullWidth
                  onClick={() => {
                    const content = prompt('Edit memory', memory.content)?.trim();
                    if (content && content !== memory.content) update.mutate({ content });
                  }}
                >
                  Edit Memory
                </Button>
                <Button variant="secondary" fullWidth onClick={() => router.push('/memory-graph')}>
                  View Graph
                </Button>
                <Button
                  variant="outline"
                  fullWidth
                  disabled={repair.isPending}
                  onClick={() =>
                    repair.mutate(
                      { memoryId: id, strategy: 'validation' },
                      { onSuccess: () => router.push('/repair-center') }
                    )
                  }
                >
                  Start Repair
                </Button>
              </CardBody>
            </Card>
          </div>
        </div>
      </main>
    </div>
  );
}
