'use client';

import { AlertCircle, AlertTriangle, Shield } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { useResolveSecurityIncident, useSecurityIncidents } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export default function SecurityPage() {
  const resolve = useResolveSecurityIncident();
  const router = useRouter();
  const [page, setPage] = useState(1);
  const [filterSeverity, setFilterSeverity] = useState<string | undefined>(undefined);
  const [filterResolved, setFilterResolved] = useState<boolean | undefined>(undefined);
  const { data: incidents, isLoading } = useSecurityIncidents({
    page,
    limit: 20,
    severity: filterSeverity,
    resolved: filterResolved,
  });

  const getSeverityColor = (severity: string) => {
    const colors: Record<string, 'primary' | 'success' | 'warning' | 'danger'> = {
      low: 'primary',
      medium: 'warning',
      high: 'danger',
      critical: 'danger',
    };
    return colors[severity] || 'slate';
  };

  const getIncidentIcon = (type: string) => {
    const icons: Record<string, string> = {
      access_violation: '🔐',
      poison_attempt: '☠️',
      unauthorized_modification: '✏️',
      anomaly: '⚠️',
      threshold_breach: '📊',
    };
    return icons[type] || '❓';
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Security Dashboard</h1>
          <p className="text-slate-600">Monitor security incidents and system health</p>
        </div>

        {/* Summary Cards */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-6">
          <Card>
            <CardBody>
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-slate-600 mb-1">Total Incidents</p>
                  <p className="text-3xl font-bold text-slate-900">{incidents?.total || 0}</p>
                </div>
                <AlertCircle size={28} className="text-warning-600" />
              </div>
            </CardBody>
          </Card>

          <Card>
            <CardBody>
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-slate-600 mb-1">Unresolved</p>
                  <p className="text-3xl font-bold text-danger-600">
                    {incidents?.data.filter((i) => !i.resolved).length || 0}
                  </p>
                </div>
                <AlertTriangle size={28} className="text-danger-600" />
              </div>
            </CardBody>
          </Card>

          <Card>
            <CardBody>
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm text-slate-600 mb-1">System Status</p>
                  <p className="text-3xl font-bold text-success-600">Secure</p>
                </div>
                <Shield size={28} className="text-success-600" />
              </div>
            </CardBody>
          </Card>
        </div>

        {/* Filters */}
        <Card className="mb-6">
          <CardBody>
            <div className="space-y-3">
              <div>
                <p className="text-sm font-medium text-slate-900 mb-2">Severity</p>
                <div className="flex flex-wrap gap-2">
                  <Button
                    variant={!filterSeverity ? 'primary' : 'secondary'}
                    size="sm"
                    onClick={() => setFilterSeverity(undefined)}
                  >
                    All
                  </Button>
                  {['low', 'medium', 'high', 'critical'].map((severity) => (
                    <Button
                      key={severity}
                      variant={filterSeverity === severity ? 'primary' : 'secondary'}
                      size="sm"
                      onClick={() => setFilterSeverity(severity)}
                    >
                      {severity.charAt(0).toUpperCase() + severity.slice(1)}
                    </Button>
                  ))}
                </div>
              </div>
              <div>
                <p className="text-sm font-medium text-slate-900 mb-2">Status</p>
                <div className="flex flex-wrap gap-2">
                  <Button
                    variant={filterResolved === undefined ? 'primary' : 'secondary'}
                    size="sm"
                    onClick={() => setFilterResolved(undefined)}
                  >
                    All
                  </Button>
                  <Button
                    variant={filterResolved === false ? 'primary' : 'secondary'}
                    size="sm"
                    onClick={() => setFilterResolved(false)}
                  >
                    Unresolved
                  </Button>
                  <Button
                    variant={filterResolved === true ? 'primary' : 'secondary'}
                    size="sm"
                    onClick={() => setFilterResolved(true)}
                  >
                    Resolved
                  </Button>
                </div>
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Incidents List */}
        {!isLoading && incidents && incidents.data.length > 0 ? (
          <div className="space-y-4">
            {incidents.data.map((incident) => (
              <Card key={incident.id} className={incident.resolved ? '' : 'border-danger-200 border-l-4'}>
                <CardBody>
                  <div className="flex flex-col md:flex-row md:items-start md:justify-between gap-4">
                    <div className="flex-1">
                      <div className="flex items-center gap-3 mb-2">
                        <span className="text-2xl">{getIncidentIcon(incident.type)}</span>
                        <div>
                          <p className="font-semibold text-slate-900 capitalize">{incident.type.replace('_', ' ')}</p>
                          <p className="text-xs text-slate-600">{new Date(incident.timestamp).toLocaleString()}</p>
                        </div>
                        <Badge variant={getSeverityColor(incident.severity)} size="sm">
                          {incident.severity}
                        </Badge>
                      </div>

                      <p className="text-slate-900 mb-2">{incident.description}</p>

                      {incident.source && (
                        <p className="text-sm text-slate-600 mb-2">
                          <span className="font-medium">Source:</span> {incident.source}
                        </p>
                      )}

                      {incident.affectedMemories.length > 0 && (
                        <div className="mb-2">
                          <p className="text-sm font-medium text-slate-600 mb-1">Affected Memories:</p>
                          <div className="flex flex-wrap gap-2">
                            {incident.affectedMemories.slice(0, 3).map((memId, idx) => (
                              <Badge key={idx} variant="slate" size="sm">
                                {memId}
                              </Badge>
                            ))}
                            {incident.affectedMemories.length > 3 && (
                              <Badge variant="slate" size="sm">
                                +{incident.affectedMemories.length - 3} more
                              </Badge>
                            )}
                          </div>
                        </div>
                      )}

                      {incident.resolved && incident.resolution && (
                        <div className="p-2 bg-success-50 rounded border border-success-200 mt-2">
                          <p className="text-sm text-success-700">
                            <span className="font-medium">Resolution:</span> {incident.resolution}
                          </p>
                        </div>
                      )}
                    </div>

                    <div className="flex flex-col gap-2">
                      {!incident.resolved && (
                        <>
                          <Button
                            variant="primary"
                            size="sm"
                            onClick={() => router.push('/memories/' + incident.affectedMemories[0])}
                          >
                            Investigate
                          </Button>
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => {
                              const resolution = prompt('How was this incident resolved?')?.trim();
                              if (resolution) resolve.mutate({ incidentId: incident.id, resolution });
                            }}
                          >
                            Resolve
                          </Button>
                        </>
                      )}
                      {incident.resolved && (
                        <Button variant="outline" size="sm" disabled>
                          Resolved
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
              <Shield className="w-12 h-12 text-success-600 mx-auto mb-4" />
              <h3 className="text-lg font-semibold text-slate-900 mb-2">No security incidents</h3>
              <p className="text-slate-600">System is operating securely</p>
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
