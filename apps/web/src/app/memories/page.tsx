'use client';

import { AlertTriangle, ChevronLeft, ChevronRight, ExternalLink, Search } from 'lucide-react';
import Link from 'next/link';
import { useState } from 'react';
import { useAgents, useCreateMemory, useMemories, useSearchMemories, useUserSettings } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Progress } from '@/components/ui/progress';
import { Memory } from '@/types';

export default function MemoriesPage() {
  const { data: settings } = useUserSettings();
  const create = useCreateMemory();
  const { data: agents } = useAgents({ status: 'active', limit: 100 });
  const [page, setPage] = useState(1);
  const [searchInput, setSearchInput] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const pageSize = settings?.display.itemsPerPage || 20;
  const [filters, setFilters] = useState({
    status: [] as string[],
    sourceType: [] as string[],
  });

  const { data: allMemories, isLoading: allLoading } = useMemories({
    page,
    limit: pageSize,
    status: filters.status.length > 0 ? (filters.status as any) : undefined,
    sourceType: filters.sourceType.length > 0 ? (filters.sourceType as any) : undefined,
  });

  const { data: searchResults, isLoading: searchLoading } = useSearchMemories(searchQuery, {
    status: filters.status as Memory['status'][],
    sourceType: filters.sourceType as Memory['sourceType'][],
    page,
    limit: pageSize,
  });

  const isLoading = searchQuery ? searchLoading : allLoading;
  const data = searchQuery ? searchResults : allMemories;

  const statusOptions = ['active', 'contested', 'quarantined', 'superseded'];
  const sourceTypeOptions = ['user', 'agent', 'system', 'external'];

  const toggleFilter = (type: 'status' | 'sourceType', value: string) => {
    setFilters((prev) => ({
      ...prev,
      [type]: prev[type].includes(value) ? prev[type].filter((v) => v !== value) : [...prev[type], value],
    }));
    setPage(1);
  };

  const getTrustScoreBadge = (score: number) => {
    if (score >= 0.8) return { variant: 'success' as const, label: 'High Trust' };
    if (score >= 0.5) return { variant: 'primary' as const, label: 'Medium Trust' };
    if (score >= 0.3) return { variant: 'warning' as const, label: 'Low Trust' };
    return { variant: 'danger' as const, label: 'Untrusted' };
  };

  const getStatusBadge = (status: Memory['status']) => {
    const statusConfig: Record<
      Memory['status'],
      { variant: 'primary' | 'success' | 'warning' | 'danger' | 'slate'; label: string }
    > = {
      active: { variant: 'success', label: 'Active' },
      contested: { variant: 'warning', label: 'Contested' },
      quarantined: { variant: 'danger', label: 'Quarantined' },
      superseded: { variant: 'slate', label: 'Superseded' },
      expired: { variant: 'slate', label: 'Expired' },
      repair_pending: { variant: 'primary', label: 'Repair Pending' },
      deletion_pending: { variant: 'danger', label: 'Deletion Pending' },
      deleted: { variant: 'slate', label: 'Deleted' },
    };
    return statusConfig[status] || { variant: 'slate' as const, label: status };
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {/* Header */}
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Memory Explorer</h1>
          <p className="text-slate-600">Search and browse all memories in the system</p>
        </div>

        <form
          className="bg-white border rounded-xl p-5 mb-6 space-y-3"
          onSubmit={async (e) => {
            e.preventDefault();
            const form = e.currentTarget,
              values = new FormData(form);
            const content = String(values.get('content')).trim();
            if (!content) return;
            try {
              await create.mutateAsync({
                content,
                agentId: String(values.get('agentId') || '') || undefined,
              });
              form.reset();
              setPage(1);
              setSearchQuery('');
              setSearchInput('');
              setFilters({ status: [], sourceType: [] });
            } catch {
              /* The form displays the error below. */
            }
          }}
        >
          <textarea
            aria-label="Memory content"
            placeholder="Write a memory, or use key: value to compare facts"
            name="content"
            className="p-3 w-full rounded border"
            required
            maxLength={8000}
          />
          <div className="flex gap-3 flex-wrap">
            <select className="border rounded px-3" aria-label="Memory source" name="agentId">
              <option value="">My account</option>
              {agents?.data.map((agent) => (
                <option key={agent.id} value={agent.id}>
                  {agent.name}
                </option>
              ))}
            </select>
            <Button type="submit" disabled={create.isPending}>
              Add Memory
            </Button>
          </div>
          {create.isError && <p role="alert">Could not save your memory. Refresh and retry.</p>}
        </form>
        {/* Search Bar */}
        <Card className="mb-6">
          <CardBody>
            <form
              className="flex gap-2"
              onSubmit={(event) => {
                event.preventDefault();
                setPage(1);
                setSearchQuery(searchInput.trim());
              }}
            >
              <div className="flex-1 relative">
                <Search className="absolute left-3 top-3 text-slate-400" size={20} />
                <input
                  type="text"
                  placeholder="Search memory content..."
                  value={searchInput}
                  onChange={(e) => setSearchInput(e.target.value)}
                  className="w-full pl-10 pr-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                />
              </div>
              <Button variant="primary" type="submit">
                Search
              </Button>
              <Button
                variant="secondary"
                type="button"
                onClick={() => {
                  setSearchInput('');
                  setSearchQuery('');
                  setPage(1);
                }}
              >
                Clear
              </Button>
            </form>
          </CardBody>
        </Card>

        {/* Filters */}
        <Card className="mb-6">
          <CardBody>
            <div className="space-y-4">
              <div>
                <p className="text-sm font-medium text-slate-900 mb-2">Status</p>
                <div className="flex flex-wrap gap-2">
                  {statusOptions.map((status) => (
                    <button
                      key={status}
                      onClick={() => toggleFilter('status', status)}
                      className={`px-3 py-1.5 rounded-lg text-sm font-medium transition-colors ${
                        filters.status.includes(status)
                          ? 'bg-primary-600 text-white'
                          : 'bg-slate-200 text-slate-700 hover:bg-slate-300'
                      }`}
                    >
                      {status}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <p className="text-sm font-medium text-slate-900 mb-2">Source Type</p>
                <div className="flex flex-wrap gap-2">
                  {sourceTypeOptions.map((type) => (
                    <button
                      key={type}
                      onClick={() => toggleFilter('sourceType', type)}
                      className={`px-3 py-1.5 rounded-lg text-sm font-medium transition-colors ${
                        filters.sourceType.includes(type)
                          ? 'bg-primary-600 text-white'
                          : 'bg-slate-200 text-slate-700 hover:bg-slate-300'
                      }`}
                    >
                      {type}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Loading State */}
        {isLoading && (
          <div className="space-y-4">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="h-24 bg-slate-200 rounded-lg animate-pulse" />
            ))}
          </div>
        )}

        {/* Memories List */}
        {!isLoading && data && data.data.length > 0 && (
          <>
            <div className={settings?.display.compactMode ? 'space-y-1 mb-8' : 'space-y-4 mb-8'}>
              {data.data.map((memory) => {
                const trustBadge = getTrustScoreBadge(memory.trustScore);
                const statusBadge = getStatusBadge(memory.status);

                return (
                  <Card key={memory.id} className="hover:shadow-md transition-shadow">
                    <CardBody className={settings?.display.compactMode ? '!py-2' : ''}>
                      <div className="flex flex-col md:flex-row md:items-start md:justify-between gap-4">
                        <div className="flex-1">
                          <div className="flex items-center gap-3 mb-2">
                            <Badge variant={statusBadge.variant} size="sm">
                              {statusBadge.label}
                            </Badge>
                            <Badge variant={trustBadge.variant} size="sm">
                              {trustBadge.label}
                            </Badge>
                          </div>

                          <p className="text-slate-900 font-medium mb-2 line-clamp-2">{memory.content}</p>

                          <div className="text-sm text-slate-600 space-y-1">
                            <p>
                              <span className="font-medium">Source:</span> {memory.source} ({memory.sourceType})
                            </p>
                            <p>
                              <span className="font-medium">Created:</span>{' '}
                              {new Date(memory.createdAt).toLocaleDateString()}
                            </p>
                          </div>

                          <div className="mt-3">
                            <div className="flex items-center justify-between mb-1">
                              <span className="text-xs text-slate-600">Trust Score</span>
                              <span className="text-xs font-medium text-slate-900">
                                {(memory.trustScore * 100).toFixed(0)}%
                              </span>
                            </div>
                            <Progress value={memory.trustScore * 100} max={100} variant="primary" size="sm" />
                          </div>
                        </div>

                        <Link href={`/memories/${memory.id}`}>
                          <Button variant="outline" size="sm">
                            <ExternalLink size={16} className="mr-2" />
                            View Details
                          </Button>
                        </Link>
                      </div>
                    </CardBody>
                  </Card>
                );
              })}
            </div>

            {/* Pagination */}
            <div className="flex items-center justify-between">
              <p className="text-sm text-slate-600">
                Showing {(page - 1) * pageSize + 1} to {Math.min(page * pageSize, data.total)} of {data.total} memories
              </p>
              <div className="flex items-center gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  disabled={page === 1}
                  onClick={() => setPage(Math.max(1, page - 1))}
                >
                  <ChevronLeft size={18} />
                </Button>
                <span className="text-sm font-medium text-slate-900">
                  Page {page} of {Math.max(1, Math.ceil(data.total / pageSize))}
                </span>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={page >= Math.max(1, Math.ceil(data.total / pageSize))}
                  onClick={() => setPage(page + 1)}
                >
                  <ChevronRight size={18} />
                </Button>
              </div>
            </div>
          </>
        )}

        {/* Empty State */}
        {!isLoading && data && data.data.length === 0 && (
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <AlertTriangle className="w-12 h-12 text-slate-400 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">No memories found</h3>
              <p className="text-slate-600">Try adjusting your search filters or clearing the search query</p>
            </CardBody>
          </Card>
        )}
      </main>
    </div>
  );
}
