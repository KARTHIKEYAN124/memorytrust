/** MemoryTrust client targeting the Spring API, with local-demo compatibility. */
import { APIClient, APIClientConfig } from "./api.js";
import {
  AuthResponse, ConflictReport, ConflictResolution, ConflictType, Memory, MemoryHistory,
  MemoryPage, MemoryStatus, MemoryTrustAssessment, Provenance, RepairRequest, SearchQuery,
  SearchResponse, TrustLevel, VerificationMethod, VerificationResult,
} from "./types.js";

export interface MemoryTrustConfig extends APIClientConfig { workspaceId?: number; }
type Dict = Record<string, any>;

const date = (value: unknown): Date | undefined => value ? new Date(value as string) : undefined;

export class MemoryTrust {
  private apiClient: APIClient;
  private workspaceId?: number;
  private demo: boolean;

  constructor(config: MemoryTrustConfig) {
    if (!(config.baseURL ?? config.baseUrl ?? config.apiUrl)) throw new Error("baseURL, baseUrl, or apiUrl is required");
    this.apiClient = new APIClient(config);
    this.workspaceId = config.workspaceId;
    this.demo = config.demo ?? false;
  }

  close(): void { this.apiClient.close(); }

  private workspace(workspaceId?: number): number | undefined {
    return workspaceId ?? this.workspaceId;
  }

  private requiredWorkspace(workspaceId?: number): number {
    const value = this.workspace(workspaceId);
    if (value === undefined) throw new Error("workspaceId is required by the Spring API");
    return value;
  }

  private parseMemory(value: Dict): Memory {
    const provenance = value.provenance ? {
      sourceId: value.provenance.sourceId ?? value.provenance.source_id ?? "",
      sourceType: value.provenance.sourceType ?? value.provenance.source_type ?? "",
      sourceUrl: value.provenance.sourceUrl ?? value.provenance.source_url,
      capturedAt: date(value.provenance.capturedAt ?? value.provenance.captured_at ?? value.provenance.timestamp),
      capturedBy: value.provenance.capturedBy ?? value.provenance.captured_by ?? value.provenance.sourceAgent ?? "",
      checksum: value.provenance.checksum ?? "", metadata: value.provenance.metadata,
    } as Provenance : undefined;
    return {
      id: String(value.id), externalId: value.externalId ?? value.external_id,
      workspaceId: value.workspaceId ?? value.workspace_id, agentId: value.agentId ?? value.agent_id ?? "",
      content: value.content, summary: value.summary, category: value.category,
      tags: value.tags ?? [], provenance, status: value.status ?? MemoryStatus.CANDIDATE,
      trustLevel: value.trustLevel ?? value.trust_level, trustScore: value.trustScore ?? value.trust_score,
      sourceContext: value.sourceContext ?? value.source_context,
      createdAt: date(value.createdAt ?? value.created_at)!, updatedAt: date(value.updatedAt ?? value.updated_at)!,
      expiresAt: date(value.expiresAt ?? value.expires_at), embeddings: value.embeddings,
      relatedMemoryIds: value.relatedMemoryIds ?? value.related_memory_ids ?? [], metadata: value.metadata ?? {},
    };
  }

  private page(response: unknown): { items: Dict[]; total: number; page?: number; size?: number; totalPages?: number } {
    if (Array.isArray(response)) return { items: response, total: response.length };
    const value = response as Dict;
    const items = value.content ?? value.data ?? value.memories ?? [];
    return { items, total: value.totalElements ?? value.totalCount ?? value.total ?? items.length,
      page: value.number ?? value.page, size: value.size ?? value.limit, totalPages: value.totalPages };
  }

  async register(username: string, email: string, password: string, options?: {
    firstName?: string; lastName?: string; name?: string; confirmPassword?: string;
  }): Promise<AuthResponse> {
    const response = await this.apiClient.post<AuthResponse>("/auth/register", {
      username, email, password, firstName: options?.firstName, lastName: options?.lastName,
      name: options?.name ?? ([options?.firstName, options?.lastName].filter(Boolean).join(" ") || username),
      confirmPassword: options?.confirmPassword ?? password,
    });
    return this.applyAuth(response.data);
  }

  async login(usernameOrEmail: string, password: string): Promise<AuthResponse> {
    const response = await this.apiClient.post<AuthResponse>("/auth/login", { usernameOrEmail, email: usernameOrEmail, password });
    return this.applyAuth(response.data);
  }

  private applyAuth(value: AuthResponse): AuthResponse {
    const auth = { ...value };
    if (auth.user) {
      auth.userId = String(auth.user.id); auth.email = auth.user.email; auth.username = auth.user.name;
    }
    if (auth.accessToken) this.apiClient.setAccessToken(auth.accessToken);
    return auth;
  }

  async logout(): Promise<void> {
    await this.apiClient.post<unknown>("/auth/logout", {});
    this.apiClient.clearSession();
  }

  async addMemory(agentId: string, content: string, options?: {
    tags?: string[]; provenance?: Record<string, unknown>; expiresAt?: Date;
    workspaceId?: number; externalId?: string; metadata?: Record<string, string>;
  }): Promise<Memory> {
    if (!agentId) throw new Error("agentId is required");
    if (!content) throw new Error("content is required");
    const data: Dict = { agentId, content, tags: options?.tags ?? [], externalId: options?.externalId ?? globalThis.crypto.randomUUID() };
    const workspaceId = this.workspace(options?.workspaceId);
    if (workspaceId !== undefined) data.workspaceId = workspaceId;
    if (options?.provenance) data.sourceContext = options.provenance.sourceContext ?? options.provenance.source_context ?? JSON.stringify(options.provenance);
    if (options?.expiresAt) data.expiresAt = options.expiresAt.toISOString();
    if (options?.metadata) data.metadata = options.metadata;
    const response = await this.apiClient.post<Dict>("/memories", data);
    return this.parseMemory(response.data);
  }

  async listMemories(options?: { workspaceId?: number; page?: number; size?: number }): Promise<MemoryPage> {
    const page = options?.page ?? 0, size = options?.size ?? 20;
    const response = this.demo
      ? await this.apiClient.get<unknown>("/memories", { page: page + 1, limit: size })
      : await this.apiClient.get<unknown>(`/memories/workspace/${this.requiredWorkspace(options?.workspaceId)}`, { page, size });
    const value = this.page(response.data);
    return { memories: value.items.map((item) => this.parseMemory(item)), totalCount: value.total,
      page: value.page ?? page, size: value.size ?? size, totalPages: value.totalPages ?? Math.ceil(value.total / size) };
  }

  async searchMemories(query: SearchQuery, workspaceId?: number): Promise<SearchResponse> {
    const limit = query.limit ?? 10, offset = query.offset ?? 0;
    const response = this.demo
      ? await this.apiClient.get<unknown>("/memories/search", { query: query.query, limit, offset,
          tags: query.tags?.join(","), status: query.status })
      : await this.apiClient.get<unknown>(`/memories/workspace/${this.requiredWorkspace(workspaceId)}`,
          { page: Math.floor(offset / limit), size: limit });
    const value = this.page(response.data);
    let memories = value.items.map((item) => this.parseMemory(item));
    if (!this.demo) memories = memories.filter((memory) => memory.content.toLowerCase().includes(query.query.toLowerCase())
      && (!query.tags?.length || query.tags.some((tag) => memory.tags.includes(tag)))
      && (!query.status || memory.status === query.status));
    return { memories, totalCount: this.demo ? value.total : memories.length, limit, offset, relevanceScores: {} };
  }

  async getMemory(memoryId: string, workspaceId?: number): Promise<Memory> {
    const response = await this.apiClient.get<Dict>(`/memories/${memoryId}`,
      this.demo ? {} : { workspaceId: this.requiredWorkspace(workspaceId) });
    return this.parseMemory(response.data);
  }

  async updateMemory(memoryId: string, options?: {
    content?: string; tags?: string[]; status?: MemoryStatus; workspaceId?: number;
    summary?: string; category?: string; metadata?: Record<string, string>; changeReason?: string;
  }): Promise<Memory> {
    let content = options?.content;
    if (!this.demo && content === undefined) content = (await this.getMemory(memoryId, options?.workspaceId)).content;
    const data: Dict = {};
    for (const [key, value] of Object.entries({ content, tags: options?.tags,
      status: options?.status, summary: options?.summary, category: options?.category,
      metadata: options?.metadata, changeReason: options?.changeReason })) if (value !== undefined) data[key] = value;
    const response = await this.apiClient.put<Dict>(`/memories/${memoryId}`, data,
      this.demo ? {} : { workspaceId: this.requiredWorkspace(options?.workspaceId) });
    return this.parseMemory(response.data);
  }

  async deleteMemory(memoryId: string, reason?: string, workspaceId?: number): Promise<void> {
    await this.apiClient.delete(`/memories/${memoryId}`, reason ? { reason } : {},
      this.demo ? {} : { workspaceId: this.requiredWorkspace(workspaceId) });
  }

  async verifyMemory(memoryId: string, verificationMethod?: VerificationMethod,
    options?: { workspaceId?: number; approved?: boolean }): Promise<VerificationResult> {
    const approved = options?.approved ?? true;
    await this.apiClient.post(`/memories/${memoryId}/validate`, {},
      { approved, ...(this.demo ? {} : { workspaceId: this.requiredWorkspace(options?.workspaceId) }) });
    return { memoryId, verificationMethod: verificationMethod ?? VerificationMethod.SOURCE_VALIDATION,
      isValid: approved, confidence: 0, details: {}, verifiedAt: new Date() };
  }

  async getMemoryHistory(memoryId: string, limit: number = 10, offset: number = 0): Promise<MemoryHistory[]> {
    const response = await this.apiClient.get<Dict[]>(`/memories/${memoryId}/audit-trail`);
    return response.data.slice(offset, offset + limit).map((event, index) => ({
      memoryId: String(event.memoryId ?? memoryId), version: index + offset + 1,
      content: event.newValue ?? "", status: "", changedBy: event.actor ?? "",
      changeReason: event.actionDescription ?? event.eventType ?? "", changedAt: date(event.createdAt)!,
      metadata: event.metadata ?? {},
    }));
  }

  private parseConflict(value: Dict): ConflictReport {
    return {
      id: String(value.id), agentId: value.agentId,
      memoryIds: (value.memoryIds ?? [value.primaryMemoryId, value.conflictingMemoryId].filter((id) => id !== undefined)).map(String),
      conflictType: value.conflictType, description: value.description ?? "", severity: value.severity ?? "MEDIUM",
      status: value.status, similarityScore: value.similarityScore, evidence: value.evidence ?? {},
      suggestedResolution: value.resolutionStrategy ?? value.suggestedResolution,
      reportedAt: date(value.detectedAt ?? value.createdAt ?? value.reportedAt), resolvedAt: date(value.resolvedAt),
      resolutionMethod: value.resolutionStrategy, metadata: {},
    };
  }

  async listConflicts(options?: { workspaceId?: number; status?: string; page?: number; size?: number }): Promise<ConflictReport[]> {
    const response = this.demo
      ? await this.apiClient.get<unknown>("/conflicts", { page: (options?.page ?? 0) + 1, limit: options?.size ?? 20 })
      : await this.apiClient.get<unknown>(`/conflicts/workspace/${this.requiredWorkspace(options?.workspaceId)}`,
          { status: options?.status ?? "UNRESOLVED", page: options?.page ?? 0, size: options?.size ?? 20 });
    return this.page(response.data).items.map((item) => this.parseConflict(item));
  }

  /** Spring detects conflicts automatically; this returns its matching record. */
  async reportConflict(agentId: string, memoryIds: string[], conflictType: ConflictType,
    description: string, evidence?: Record<string, unknown>): Promise<ConflictReport> {
    if (!agentId || !memoryIds.length || !conflictType) throw new Error("agentId, memoryIds, and conflictType are required");
    const response = await this.apiClient.get<Dict[]>(`/conflicts/memory/${memoryIds[0]}`);
    const match = response.data.find((item) => item.conflictType === conflictType);
    if (!match) throw new Error(`Conflict for memory ${memoryIds[0]} not found`);
    return this.parseConflict(match);
  }

  async resolveConflict(conflictId: string, strategy: string, rationale?: string): Promise<ConflictResolution> {
    const demoStrategies: Record<string, string> = { RETAIN_PRIMARY: "keep_primary", RETAIN_CONFLICTING: "keep_conflicting" };
    const response = await this.apiClient.post<Dict>(`/conflicts/${conflictId}/resolve`, this.demo
      ? { resolution: demoStrategies[strategy] ?? strategy.toLowerCase() }
      : { conflictId, strategy, rationale });
    const value = this.demo ? { conflictId: response.data.id, ...response.data, strategy } : response.data;
    return { conflictId: String(value.conflictId), status: value.status, strategy: value.strategy,
      retainedMemoryId: value.retainedMemoryId?.toString(), supersededMemoryId: value.supersededMemoryId?.toString(),
      resolvedAt: date(value.resolvedAt), description: value.description };
  }

  private parseRepair(value: Dict): RepairRequest {
    return { id: String(value.id), jobId: value.jobId, memoryId: String(value.memoryId),
      workspaceId: value.workspaceId, agentId: value.initiatedBy, repairType: value.strategy ?? "",
      description: value.reasoning ?? "", proposedContent: value.proposedCorrection,
      evidenceReferences: [], priority: "MEDIUM", requestedAt: date(value.createdAt ?? value.startedAt),
      completedAt: date(value.completedAt), status: value.status ?? "PENDING", strategy: value.strategy,
      result: value.result };
  }

  async requestRepair(memoryId: string, agentId: string, repairType: string, description: string,
    options?: { proposedContent?: string; priority?: string }): Promise<RepairRequest> {
    const response = await this.apiClient.post<Dict>("/repairs", {
      memoryId, reason: description, strategy: repairType, evidence: options?.proposedContent,
      requiresApproval: options?.priority === "HIGH",
    }, this.demo ? {} : { userId: agentId });
    return this.parseRepair(response.data);
  }

  async getTrustAssessment(memoryId: string, workspaceId?: number): Promise<MemoryTrustAssessment> {
    const memory = await this.getMemory(memoryId, workspaceId);
    return { memoryId: memory.id, trustScore: memory.trustScore ?? 0,
      trustLevel: memory.trustLevel ?? TrustLevel.UNKNOWN, factors: {}, verificationResults: [],
      assessedAt: memory.updatedAt };
  }
}

export default MemoryTrust;
