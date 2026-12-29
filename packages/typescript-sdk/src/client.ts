/**
 * MemoryTrust SDK Client for TypeScript.
 */

import { APIClient, APIClientConfig } from "./api";
import {
  ConflictReport,
  ConflictType,
  Memory,
  MemoryHistory,
  MemoryStatus,
  MemoryTrustAssessment,
  RepairRequest,
  SearchQuery,
  SearchResponse,
  TrustLevel,
  VerificationMethod,
  VerificationResult,
} from "./types";

export interface MemoryTrustConfig extends APIClientConfig {
  apiKey: string;
  baseURL: string;
}

/**
 * MemoryTrust client for managing memories, verification, and conflict resolution.
 */
export class MemoryTrust {
  private apiClient: APIClient;

  constructor(config: MemoryTrustConfig) {
    if (!config.baseURL) {
      throw new Error("baseURL is required");
    }
    if (!config.apiKey) {
      throw new Error("apiKey is required");
    }

    this.apiClient = new APIClient(config);
  }

  /**
   * Close the client and cleanup resources.
   */
  close(): void {
    this.apiClient.close();
  }

  /**
   * Add a new memory to the system.
   *
   * @param agentId - ID of the agent adding the memory
   * @param content - The memory content
   * @param tags - Optional tags for categorization
   * @param provenance - Optional provenance information
   * @param expiresAt - Optional expiration time
   * @returns The created Memory object
   * @throws ValidationError if parameters are invalid
   * @throws APIError if the API request fails
   */
  async addMemory(
    agentId: string,
    content: string,
    options?: {
      tags?: string[];
      provenance?: Record<string, unknown>;
      expiresAt?: Date;
    }
  ): Promise<Memory> {
    if (!agentId) {
      throw new Error("agentId is required");
    }
    if (!content) {
      throw new Error("content is required");
    }

    const data = {
      agent_id: agentId,
      content,
      tags: options?.tags || [],
    };

    if (options?.provenance) {
      Object.assign(data, { provenance: options.provenance });
    }
    if (options?.expiresAt) {
      Object.assign(data, { expires_at: options.expiresAt.toISOString() });
    }

    const response = await this.apiClient.post<Memory>("/memories", data);
    return this.parseMemory(response.data);
  }

  /**
   * Search for memories matching criteria.
   *
   * @param query - Search query object
   * @returns Search results with matching memories and scores
   * @throws ValidationError if query parameters are invalid
   * @throws APIError if the API request fails
   */
  async searchMemories(query: SearchQuery): Promise<SearchResponse> {
    const params: Record<string, unknown> = {
      query: query.query,
      limit: query.limit || 10,
      offset: query.offset || 0,
    };

    if (query.tags && query.tags.length > 0) {
      params.tags = query.tags.join(",");
    }
    if (query.status) {
      params.status = query.status;
    }
    if (query.trustLevelMin) {
      params.trust_level_min = query.trustLevelMin;
    }
    if (query.createdAfter) {
      params.created_after = query.createdAfter.toISOString();
    }
    if (query.createdBefore) {
      params.created_before = query.createdBefore.toISOString();
    }

    const response = await this.apiClient.get<SearchResponse>("/memories/search", params);
    return this.parseSearchResponse(response.data);
  }

  /**
   * Retrieve a specific memory by ID.
   *
   * @param memoryId - ID of the memory to retrieve
   * @returns The Memory object
   * @throws NotFoundError if the memory is not found
   * @throws APIError if the API request fails
   */
  async getMemory(memoryId: string): Promise<Memory> {
    const response = await this.apiClient.get<Memory>(`/memories/${memoryId}`);
    return this.parseMemory(response.data);
  }

  /**
   * Update an existing memory.
   *
   * @param memoryId - ID of the memory to update
   * @param options - Update options
   * @returns The updated Memory object
   * @throws NotFoundError if the memory is not found
   * @throws ValidationError if the update is invalid
   * @throws APIError if the API request fails
   */
  async updateMemory(
    memoryId: string,
    options?: {
      content?: string;
      tags?: string[];
      status?: MemoryStatus;
    }
  ): Promise<Memory> {
    const data: Record<string, unknown> = {};

    if (options?.content !== undefined) {
      data.content = options.content;
    }
    if (options?.tags !== undefined) {
      data.tags = options.tags;
    }
    if (options?.status !== undefined) {
      data.status = options.status;
    }

    const response = await this.apiClient.patch<Memory>(
      `/memories/${memoryId}`,
      data
    );
    return this.parseMemory(response.data);
  }

  /**
   * Request deletion of a memory.
   *
   * @param memoryId - ID of the memory to delete
   * @param reason - Optional reason for deletion
   * @throws NotFoundError if the memory is not found
   * @throws APIError if the API request fails
   */
  async deleteMemory(memoryId: string, reason?: string): Promise<void> {
    const data: Record<string, unknown> = {};
    if (reason) {
      data.reason = reason;
    }

    await this.apiClient.delete(`/memories/${memoryId}`, data);
  }

  /**
   * Verify the integrity and validity of a memory.
   *
   * @param memoryId - ID of the memory to verify
   * @param verificationMethod - Optional specific verification method to use
   * @returns VerificationResult with the verification outcome
   * @throws NotFoundError if the memory is not found
   * @throws APIError if the API request fails
   */
  async verifyMemory(
    memoryId: string,
    verificationMethod?: VerificationMethod
  ): Promise<VerificationResult> {
    const data: Record<string, unknown> = {};
    if (verificationMethod) {
      data.method = verificationMethod;
    }

    const response = await this.apiClient.post<VerificationResult>(
      `/memories/${memoryId}/verify`,
      data
    );
    return this.parseVerificationResult(response.data);
  }

  /**
   * Get the change history of a memory.
   *
   * @param memoryId - ID of the memory
   * @param limit - Maximum number of history entries to return
   * @param offset - Offset for pagination
   * @returns List of MemoryHistory entries
   * @throws NotFoundError if the memory is not found
   * @throws APIError if the API request fails
   */
  async getMemoryHistory(
    memoryId: string,
    limit: number = 10,
    offset: number = 0
  ): Promise<MemoryHistory[]> {
    const params = { limit, offset };
    const response = await this.apiClient.get<{ history: MemoryHistory[] }>(
      `/memories/${memoryId}/history`,
      params
    );
    return (response.data.history || []).map((item) => this.parseMemoryHistory(item));
  }

  /**
   * Report a detected memory conflict.
   *
   * @param agentId - ID of the agent reporting the conflict
   * @param memoryIds - IDs of the conflicting memories
   * @param conflictType - Type of conflict
   * @param description - Description of the conflict
   * @param evidence - Optional evidence supporting the conflict report
   * @returns The ConflictReport object
   * @throws ValidationError if parameters are invalid
   * @throws APIError if the API request fails
   */
  async reportConflict(
    agentId: string,
    memoryIds: string[],
    conflictType: ConflictType,
    description: string,
    evidence?: Record<string, unknown>
  ): Promise<ConflictReport> {
    if (!agentId || !memoryIds || memoryIds.length === 0 || !conflictType) {
      throw new Error(
        "agentId, memoryIds (non-empty), and conflictType are required"
      );
    }

    const data = {
      agent_id: agentId,
      memory_ids: memoryIds,
      conflict_type: conflictType,
      description,
    };

    if (evidence) {
      Object.assign(data, { evidence });
    }

    const response = await this.apiClient.post<ConflictReport>(
      "/conflicts/report",
      data
    );
    return this.parseConflictReport(response.data);
  }

  /**
   * Request repair of a conflicted or damaged memory.
   *
   * @param memoryId - ID of the memory to repair
   * @param agentId - ID of the agent requesting the repair
   * @param repairType - Type of repair
   * @param description - Description of what needs repair
   * @param options - Additional repair options
   * @returns The RepairRequest object
   * @throws ValidationError if parameters are invalid
   * @throws APIError if the API request fails
   */
  async requestRepair(
    memoryId: string,
    agentId: string,
    repairType: string,
    description: string,
    options?: {
      proposedContent?: string;
      priority?: string;
    }
  ): Promise<RepairRequest> {
    const data = {
      memory_id: memoryId,
      agent_id: agentId,
      repair_type: repairType,
      description,
      priority: options?.priority || "MEDIUM",
    };

    if (options?.proposedContent) {
      Object.assign(data, { proposed_content: options.proposedContent });
    }

    const response = await this.apiClient.post<RepairRequest>(
      "/repairs/request",
      data
    );
    return this.parseRepairRequest(response.data);
  }

  /**
   * Get the trust assessment for a memory.
   *
   * @param memoryId - ID of the memory
   * @returns MemoryTrustAssessment with trust score and factors
   * @throws NotFoundError if the memory is not found
   * @throws APIError if the API request fails
   */
  async getTrustAssessment(memoryId: string): Promise<MemoryTrustAssessment> {
    const response = await this.apiClient.get<MemoryTrustAssessment>(
      `/memories/${memoryId}/trust-assessment`
    );
    return this.parseTrustAssessment(response.data);
  }

  // Private helper methods for parsing responses with snake_case to camelCase conversion

  private parseMemory(data: unknown): Memory {
    const obj = data as Record<string, unknown>;
    return {
      id: obj.id as string,
      agentId: obj.agent_id as string,
      content: obj.content as string,
      tags: (obj.tags as string[]) || [],
      provenance: {
        sourceId: (obj.provenance as Record<string, unknown>)?.source_id as string,
        sourceType: (obj.provenance as Record<string, unknown>)?.source_type as string,
        sourceUrl: (obj.provenance as Record<string, unknown>)?.source_url as string | undefined,
        capturedAt: new Date((obj.provenance as Record<string, unknown>)?.captured_at as string),
        capturedBy: (obj.provenance as Record<string, unknown>)?.captured_by as string,
        checksum: (obj.provenance as Record<string, unknown>)?.checksum as string,
        metadata: (obj.provenance as Record<string, unknown>)?.metadata as Record<string, unknown> | undefined,
      },
      status: obj.status as MemoryStatus,
      trustLevel: obj.trust_level as TrustLevel,
      createdAt: new Date(obj.created_at as string),
      updatedAt: new Date(obj.updated_at as string),
      expiresAt: obj.expires_at ? new Date(obj.expires_at as string) : undefined,
      embeddings: obj.embeddings as number[] | undefined,
      relatedMemoryIds: (obj.related_memory_ids as string[]) || [],
      metadata: (obj.metadata as Record<string, unknown>) || {},
    };
  }

  private parseSearchResponse(data: unknown): SearchResponse {
    const obj = data as Record<string, unknown>;
    return {
      memories: (obj.memories as unknown[]).map((m) => this.parseMemory(m)),
      totalCount: obj.total_count as number,
      limit: obj.limit as number,
      offset: obj.offset as number,
      relevanceScores: (obj.relevance_scores as Record<string, number>) || {},
    };
  }

  private parseVerificationResult(data: unknown): VerificationResult {
    const obj = data as Record<string, unknown>;
    return {
      memoryId: obj.memory_id as string,
      verificationMethod: obj.verification_method as VerificationMethod,
      isValid: obj.is_valid as boolean,
      confidence: obj.confidence as number,
      details: (obj.details as Record<string, unknown>) || {},
      verifiedAt: new Date(obj.verified_at as string),
    };
  }

  private parseMemoryHistory(data: unknown): MemoryHistory {
    const obj = data as Record<string, unknown>;
    return {
      memoryId: obj.memory_id as string,
      version: obj.version as number,
      content: obj.content as string,
      status: obj.status as MemoryStatus,
      changedBy: obj.changed_by as string,
      changeReason: obj.change_reason as string,
      changedAt: new Date(obj.changed_at as string),
      previousVersion: obj.previous_version as number | undefined,
      metadata: (obj.metadata as Record<string, unknown>) || {},
    };
  }

  private parseConflictReport(data: unknown): ConflictReport {
    const obj = data as Record<string, unknown>;
    return {
      id: obj.id as string,
      agentId: obj.agent_id as string,
      memoryIds: obj.memory_ids as string[],
      conflictType: obj.conflict_type as ConflictType,
      description: obj.description as string,
      severity: obj.severity as string,
      evidence: (obj.evidence as Record<string, unknown>) || {},
      suggestedResolution: obj.suggested_resolution as string | undefined,
      reportedAt: new Date(obj.reported_at as string),
      resolvedAt: obj.resolved_at ? new Date(obj.resolved_at as string) : undefined,
      resolutionMethod: obj.resolution_method as string | undefined,
      metadata: (obj.metadata as Record<string, unknown>) || {},
    };
  }

  private parseRepairRequest(data: unknown): RepairRequest {
    const obj = data as Record<string, unknown>;
    return {
      id: obj.id as string,
      memoryId: obj.memory_id as string,
      agentId: obj.agent_id as string,
      repairType: obj.repair_type as string,
      description: obj.description as string,
      proposedContent: obj.proposed_content as string | undefined,
      evidenceReferences: (obj.evidence_references as string[]) || [],
      priority: obj.priority as string,
      requestedAt: new Date(obj.requested_at as string),
      completedAt: obj.completed_at ? new Date(obj.completed_at as string) : undefined,
      status: obj.status as string,
      result: (obj.result as Record<string, unknown>) || {},
    };
  }

  private parseTrustAssessment(data: unknown): MemoryTrustAssessment {
    const obj = data as Record<string, unknown>;
    return {
      memoryId: obj.memory_id as string,
      trustScore: obj.trust_score as number,
      trustLevel: obj.trust_level as TrustLevel,
      factors: (obj.factors as Record<string, number>) || {},
      verificationResults: (obj.verification_results as Array<Record<string, unknown>>) || [],
      assessedAt: new Date(obj.assessed_at as string),
      assessmentValidUntil: new Date(obj.assessment_valid_until as string),
      assessmentNotes: obj.assessment_notes as string | undefined,
    };
  }
}

export default MemoryTrust;
