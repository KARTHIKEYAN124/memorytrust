import { randomUUID as uuid } from 'node:crypto';
import { z } from 'zod';
import type { Account } from '@/app/api/v1/[...path]/route';
import type { Memory } from '@/types';

const average = (items: Memory[]) => items.reduce((sum, m) => sum + m.trustScore, 0) / (items.length || 1);
function metrics(a: Account) {
  const all = a.memories;
  const open = a.conflicts.filter((c) => c.status === 'open');
  const held = all.filter((m) => m.status === 'quarantined').length;
  const statuses = Array.from(new Set(all.map((m) => m.status)));
  return {
    totalMemories: all.length,
    activeMemories: all.filter((m) => m.status === 'active').length,
    conflictingMemories: open.length,
    quarantinedMemories: held,
    avgTrustScore: average(all),
    systemHealth: all.length ? Math.round((100 * all.filter((m) => m.status === 'active').length) / all.length) : 100,
    memoryTrend: Array.from({ length: 7 }, (_, i) => {
      const date = new Date(Date.now() - (6 - i) * 86400000).toISOString().slice(0, 10);
      const then = all.filter((m) => m.createdAt.slice(0, 10) <= date);
      return {
        timestamp: date.slice(5),
        count: then.length,
        quarantined: then.filter((m) => m.status === 'quarantined').length,
        conflicts: open.filter((c) => c.createdAt.slice(0, 10) <= date).length,
      };
    }),
    statusBreakdown: statuses.map((status) => ({
      status,
      name: status,
      count: all.filter((m) => m.status === status).length,
    })),
    trustScoreDistribution: ['Low', 'Medium', 'High'].map((range, i) => ({
      range,
      count: all.filter((m) => (m.trustScore < 0.5 ? 0 : m.trustScore < 0.8 ? 1 : 2) === i).length,
    })),
    sourceDistribution: Array.from(new Set(all.map((m) => m.source))).map((source) => {
      const group = all.filter((m) => m.source === source);
      return {
        source,
        count: group.length,
        percentage: (group.length * 100) / all.length,
        trustScore: average(group) * 100,
      };
    }),
    topAgents: a.agents.map((agent) => {
      const group = all.filter((m) => m.agentId === agent.id);
      return {
        agentId: agent.id,
        agentName: agent.name,
        memoriesCreated: group.length,
        avgTrustScore: average(group),
        conflictRate: group.filter((m) => m.status === 'contested').length / (group.length || 1),
      };
    }),
    recentConflicts: open.slice(0, 5),
  };
}

export function workspace(a: Account, method: string, parts: string[], q: URLSearchParams, b: Record<string, unknown>) {
  const [resource, id, action] = parts;
  const path = parts.join('/');
  const now = new Date().toISOString();
  const post = method === 'POST';
  const page = Math.max(1, Number(q.get('page')) || 1);
  const limit = Math.min(100, Math.max(1, Number(q.get('limit')) || 20));
  function list<T extends object>(items: T[]) {
    const filtered = items.filter((item) =>
      ['status', 'sourceType', 'severity', 'resolved'].every((k) => {
        const values = [...q.getAll(k), ...q.getAll(k + '[]')];
        return !values.length || values.includes(String(Reflect.get(item, k)));
      })
    );
    return {
      data: filtered.slice((page - 1) * limit, page * limit),
      total: filtered.length,
      page,
      limit,
      totalPages: Math.ceil(filtered.length / limit),
    };
  }
  const memory = a.memories.find((m) => m.id === id);
  const agent = a.agents.find((m) => m.id === id);
  if (method === 'GET') {
    switch (path) {
      case 'auth/me':
        return a.user;
      case 'settings':
        return a.settings;
      case 'dashboard/metrics':
        return metrics(a);
      case 'memories':
        return list(a.memories);
      case 'memories/search':
        return list(a.memories.filter((m) => m.content.toLowerCase().includes((q.get('query') || '').toLowerCase())));
      case 'memories/quarantined':
        return list(a.memories.filter((m) => m.status === 'quarantined'));
      case 'agents':
        return list(
          a.agents.map((item) => {
            const group = a.memories.filter((m) => m.agentId === item.id);
            return { ...item, memoriesCount: group.length, avgTrustScore: average(group) };
          })
        );
      case 'conflicts':
        return list(a.conflicts);
      case 'repairs':
        return list(a.repairs);
      case 'security/incidents':
        return list(a.incidents);
      case 'knowledge-graph': {
        const sources = Array.from(new Set(a.memories.map((m) => m.source)));
        return {
          nodes: [
            ...sources.map((label) => ({ id: 's:' + label, label, type: 'source', data: {} })),
            ...a.memories.map((m) => ({
              id: m.id,
              label: m.content.slice(0, 70),
              type: 'memory',
              data: { memoryId: m.id, trustScore: m.trustScore },
            })),
          ],
          edges: a.memories.map((m) => ({
            id: m.id,
            source: 's:' + m.source,
            target: m.id,
            type: 'created_by',
          })),
        };
      }
    }
    if (resource === 'memories' && memory)
      return {
        ...memory,
        conflicts: a.conflicts.filter((c) => [c.primaryMemoryId, c.conflictingMemoryId].includes(id)),
      };
    if (resource === 'agents' && agent)
      return action === 'activity'
        ? list(
            a.memories
              .filter((m) => m.agentId === id)
              .map((m) => ({
                timestamp: m.createdAt,
                action: 'memory_created',
                memoryId: m.id,
                details: m.content,
              }))
          )
        : agent;
    if (resource === 'conflicts') return a.conflicts.find((c) => c.id === id);
    if (resource === 'repairs') return a.repairs.find((c) => c.id === id);
    return;
  }
  if (path === 'settings' && method === 'PUT') {
    const bool = z.boolean();
    const settings = z
      .object({
        theme: z.enum(['light', 'dark', 'auto']),
        notifications: z.object({
          emailNotifications: bool,
          conflictAlerts: bool,
          securityAlerts: bool,
          dailyDigest: bool,
        }),
        display: z.object({
          compactMode: bool,
          expandedGraphView: bool,
          itemsPerPage: z.number().int().min(1).max(100),
        }),
        privacy: z.object({
          shareAnalytics: bool,
          dataRetention: z.enum(['month', 'quarter', 'year', 'never']),
          allowExternalSharing: bool,
        }),
      })
      .parse(b);
    return (a.settings = { ...settings, userId: a.user.id });
  }
  if (path === 'agents' && post) {
    const name = z.string().trim().min(1).max(100).parse(b.name);
    a.agents.unshift({
      id: uuid(),
      name,
      description: z.string().max(500).optional().parse(b.description),
      createdAt: now,
      lastActivity: now,
      memoriesCount: 0,
      avgTrustScore: 0,
      apiKey: '',
      status: 'active',
    });
    return a.agents[0];
  }
  if (resource === 'agents' && agent && method === 'PUT') {
    agent.status = z.enum(['active', 'inactive', 'suspended']).parse(b.status);
    return agent;
  }
  const contentSchema = z.string().trim().min(1).max(8000);
  function revise(m: Memory, content: string) {
    m.content = content;
    m.updatedAt = now;
    m.trustScore = 0;
    m.provenance.verificationStatus = 'unverified';
    delete m.provenance.verificationMethod;
    m.versions.unshift({
      id: uuid(),
      version: m.versions.length + 1,
      content,
      createdBy: a.user.name,
      memoryId: m.id,
      createdAt: now,
    });
    m.provenance.chainOfCustody.unshift({
      timestamp: now,
      actor: a.user.name,
      action: m.versions.length === 1 ? 'Created' : 'Edited',
    });
  }
  if (path === 'memories' && post) {
    const content = contentSchema.parse(b.content);
    const origin = a.agents.find((x) => x.id === b.agentId && x.status === 'active');
    const sourceType = origin ? 'agent' : 'user';
    const m: Memory = {
      id: uuid(),
      content,
      createdAt: now,
      updatedAt: now,
      sourceType,
      agentId: origin?.id,
      source: origin?.name || a.user.name,
      trustScore: 0,
      confidenceScore: 0,
      status: 'active',
      versions: [],
      tags: [],
      provenance: {
        sourceUser: a.user.name,
        sourceAgent: origin?.name,
        sourceType,
        timestamp: now,
        verificationStatus: 'unverified',
        chainOfCustody: [],
      },
    };
    revise(m, content);
    const match = content.match(/^([^:=\n]{1,60})[:=]\s*(.+)$/);
    const prior =
      match &&
      a.memories.find(
        (x) =>
          x.status === 'active' &&
          x.content.split(/[:=]/)[0].trim().toLowerCase() === match[1].trim().toLowerCase() &&
          x.content !== content &&
          /[:=]/.test(x.content)
      );
    if (prior) {
      prior.status = m.status = 'contested';
      a.conflicts.unshift({
        id: uuid(),
        primaryMemoryId: prior.id,
        conflictingMemoryId: m.id,
        conflictType: 'value_divergence',
        severity: 'medium',
        description: 'Different values for ' + match![1],
        status: 'open',
        createdAt: now,
      });
    }
    a.memories.unshift(m);
    return m;
  }
  if (resource === 'conflicts' && post && action === 'resolve') {
    const c = a.conflicts.find((x) => x.id === id && x.status === 'open');
    if (!c) return;
    const keep = a.memories.find((m) => m.id === c.primaryMemoryId),
      other = a.memories.find((m) => m.id === c.conflictingMemoryId);
    if (!keep || !other) return;
    const decision = z.enum(['merge', 'keep_primary', 'keep_conflicting']).parse(b.resolution);
    if (decision === 'merge') revise(keep, contentSchema.parse(keep.content + '\n' + other.content));
    keep.status = decision === 'keep_conflicting' ? 'superseded' : 'active';
    other.status = decision === 'keep_conflicting' ? 'active' : 'superseded';
    c.status = 'resolved';
    c.resolvedAt = now;
    return c;
  }
  if (resource === 'security' && id === 'incidents' && parts[3] === 'resolve' && post) {
    const incident = a.incidents.find((x) => x.id === action);
    if (!incident) return;
    incident.resolution = contentSchema.parse(b.resolution);
    incident.resolved = true;
    incident.resolvedAt = now;
    return incident;
  }
  const target =
    path === 'repairs' ? a.memories.find((m) => m.id === b.memoryId) : resource === 'memories' ? memory : undefined;
  if (!target) return;
  const decision = post && action === 'quarantine-decision' ? b.decision : null;
  if (method === 'DELETE' || decision === 'delete') {
    a.memories = a.memories.filter((m) => m.id !== target.id);
    for (const conflict of a.conflicts.filter(
      (c) => c.status === 'open' && [c.primaryMemoryId, c.conflictingMemoryId].includes(target.id)
    )) {
      const survivor = a.memories.find(
        (m) => m.id === conflict.primaryMemoryId || m.id === conflict.conflictingMemoryId
      );
      if (survivor?.status === 'contested') survivor.status = 'active';
    }
    a.conflicts = a.conflicts.filter((c) => ![c.primaryMemoryId, c.conflictingMemoryId].includes(target.id));
    a.repairs = a.repairs.filter((r) => r.memoryId !== target.id);
    a.incidents = a.incidents.filter((i) => !i.affectedMemories.includes(target.id));
    return true;
  }
  if (method === 'PUT' || decision === 'restore') {
    if (b.content !== undefined) revise(target, contentSchema.parse(b.content));
    if (b.provenance && target.status === 'active') {
      const confirmed = z.object({ verificationStatus: z.enum(['verified', 'unverified']) }).parse(b.provenance);
      target.provenance.verificationStatus = confirmed.verificationStatus;
      target.trustScore = confirmed.verificationStatus === 'verified' ? 1 : 0;
      target.provenance.verificationMethod = 'Workspace owner review';
      target.provenance.chainOfCustody.unshift({
        action: confirmed.verificationStatus,
        timestamp: now,
        actor: a.user.name,
      });
    }
    if (decision === 'restore' || b.status === 'active' || b.status === 'quarantined') {
      target.status = b.status === 'quarantined' ? 'quarantined' : 'active';
      target.provenance.chainOfCustody.unshift({ action: target.status, timestamp: now, actor: a.user.name });
      if (target.status === 'quarantined')
        a.incidents.unshift({
          id: uuid(),
          severity: 'medium',
          type: 'anomaly',
          description: 'Manual quarantine by workspace owner',
          affectedMemories: [target.id],
          timestamp: now,
          resolved: false,
        });
    }
    target.updatedAt = now;
    return target;
  }
  if (post && (path === 'repairs' || decision === 'repair')) {
    const cleaned = target.content
      .trim()
      .replace(/[ \t]+$/gm, '')
      .replace(/\n{3,}/g, '\n\n');
    const changed = target.content !== cleaned;
    if (changed) revise(target, cleaned);
    a.repairs.unshift({
      id: uuid(),
      memoryId: target.id,
      status: 'completed',
      progress: 100,
      strategy: 'validation',
      startedAt: now,
      completedAt: now,
      steps: [
        {
          id: uuid(),
          name: changed ? 'Normalized whitespace' : 'Checked formatting. No changes needed.',
          status: 'completed',
        },
      ],
    });
    return decision ? target : a.repairs[0];
  }
}
