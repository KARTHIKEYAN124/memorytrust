'use client';

import { useState } from 'react';
import { useRepairWorkflows } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Progress } from '@/components/ui/progress';
import Link from 'next/link';
import { Wrench, CheckCircle, AlertTriangle, Clock } from 'lucide-react';
import { RepairWorkflow } from '@/types';

export default function RepairCenterPage() {
  const [page, setPage] = useState(1);
  const [filterStatus, setFilterStatus] = useState<string | undefined>(undefined);
  const { data: repairs, isLoading } = useRepairWorkflows({
    page,
    limit: 20,
    status: filterStatus,
  });

  const getStatusIcon = (status: RepairWorkflow['status']) => {
    switch (status) {
      case 'completed':
        return <CheckCircle size={20} className="text-success-600" />;
      case 'failed':
        return <AlertTriangle size={20} className="text-danger-600" />;
      case 'in_progress':
        return <Clock size={20} className="text-primary-600 animate-spin" />;
      default:
        return <Wrench size={20} className="text-slate-400" />;
    }
  };

  const getStatusBadge = (status: RepairWorkflow['status']) => {
    const variants: Record<
      RepairWorkflow['status'],
      'primary' | 'success' | 'warning' | 'danger' | 'slate'
    > = {
      pending: 'slate',
      in_progress: 'primary',
      completed: 'success',
      failed: 'danger',
      cancelled: 'slate',
    };
    return variants[status];
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Repair Center</h1>
          <p className="text-slate-600">Monitor and manage memory repair workflows</p>
        </div>

        {/* Filters */}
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
              {['pending', 'in_progress', 'completed', 'failed', 'cancelled'].map((status) => (
                <Button
                  key={status}
                  variant={filterStatus === status ? 'primary' : 'secondary'}
                  size="sm"
                  onClick={() => {
                    setFilterStatus(status);
                    setPage(1);
                  }}
                >
                  {status.replace('_', ' ').toUpperCase()}
                </Button>
              ))}
            </div>
          </CardBody>
        </Card>

        {/* Repairs List */}
        {!isLoading && repairs && repairs.data.length > 0 ? (
          <div className="space-y-4">
            {repairs.data.map((repair) => (
              <Card key={repair.id} className="hover:shadow-md transition-shadow">
                <CardBody>
                  <div className="flex flex-col md:flex-row md:items-start md:justify-between gap-4">
                    <div className="flex-1">
                      <div className="flex items-center gap-3 mb-3">
                        {getStatusIcon(repair.status)}
                        <div>
                          <p className="font-medium text-slate-900 capitalize">{repair.strategy} Repair</p>
                          <p className="text-sm text-slate-600">ID: {repair.memoryId}</p>
                        </div>
                        <Badge variant={getStatusBadge(repair.status)} size="sm">
                          {repair.status}
                        </Badge>
                      </div>

                      <div className="mb-3">
                        <div className="flex justify-between mb-1">
                          <span className="text-sm font-medium text-slate-700">Progress</span>
                          <span className="text-sm text-slate-600">{repair.progress}%</span>
                        </div>
                        <Progress value={repair.progress} max={100} variant="primary" size="sm" />
                      </div>

                      <div className="space-y-2">
                        {repair.steps.map((step) => (
                          <div key={step.id} className="flex items-center gap-2 text-sm">
                            <div
                              className={`w-4 h-4 rounded-full ${
                                step.status === 'completed'
                                  ? 'bg-success-600'
                                  : step.status === 'failed'
                                    ? 'bg-danger-600'
                                    : step.status === 'in_progress'
                                      ? 'bg-primary-600'
                                      : 'bg-slate-300'
                              }`}
                            />
                            <span className="text-slate-700">{step.name}</span>
                            <span className="text-xs text-slate-500">{step.status}</span>
                          </div>
                        ))}
                      </div>

                      {repair.result && (
                        <div className="mt-3 p-2 bg-slate-50 rounded border border-slate-200">
                          <p className="text-sm text-slate-900">
                            <span className="font-medium">Result:</span> {repair.result.message}
                          </p>
                        </div>
                      )}
                    </div>

                    <div className="flex flex-col gap-2">
                      <Link href={`/memories/${repair.memoryId}`}>
                        <Button variant="outline" size="sm" fullWidth>
                          View Memory
                        </Button>
                      </Link>
                      {repair.status === 'in_progress' && (
                        <Button variant="secondary" size="sm" fullWidth>
                          Pause
                        </Button>
                      )}
                      {repair.status === 'failed' && (
                        <Button variant="primary" size="sm" fullWidth>
                          Retry
                        </Button>
                      )}
                    </div>
                  </div>
                </CardBody>
              </Card>
            ))}
          </div>
        ) : !isLoading ? (
          <Card variant="outlined">
            <CardBody className="text-center py-12">
              <CheckCircle className="w-12 h-12 text-slate-400 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">No repair workflows</h3>
              <p className="text-slate-600">All memories are in good health</p>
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
