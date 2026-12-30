/** Types matching the Spring DTOs; legacy names remain available. */
export enum MemoryStatus { CANDIDATE="CANDIDATE", VALIDATING="VALIDATING", REJECTED="REJECTED", ACTIVE="ACTIVE", CONTESTED="CONTESTED", SUPERSEDED="SUPERSEDED", EXPIRED="EXPIRED", REPAIR_PENDING="REPAIR_PENDING", DELETION_PENDING="DELETION_PENDING", DELETED="DELETED" }
export enum TrustLevel { CRITICAL="CRITICAL", HIGH="HIGH", MEDIUM="MEDIUM", LOW="LOW", UNKNOWN="UNKNOWN" }
export enum ConflictType { CONTRADICTION="CONTRADICTION", SUPERSESSION="SUPERSESSION", POISONING="POISONING", TEMPORAL_VIOLATION="TEMPORAL_VIOLATION", AUTHORIZATION_BREACH="AUTHORIZATION_BREACH", UNDETERMINED="UNDETERMINED" }
export enum VerificationMethod { CHECKSUM="CHECKSUM", CRYPTOGRAPHIC="CRYPTOGRAPHIC", WITNESS="WITNESS", SOURCE_VALIDATION="SOURCE_VALIDATION", TEMPORAL_CONSISTENCY="TEMPORAL_CONSISTENCY", PATTERN_ANALYSIS="PATTERN_ANALYSIS" }

export interface Provenance {
  sourceId: string; sourceType: string; sourceUrl?: string; capturedAt?: Date;
  capturedBy: string; checksum: string; metadata?: Record<string, unknown>;
}
export interface Memory {
  id: string; externalId?: string; workspaceId?: number; agentId: string; content: string;
  summary?: string; category?: string; tags: string[]; provenance?: Provenance;
  status: MemoryStatus | string; trustLevel?: TrustLevel | string; trustScore?: number;
  sourceContext?: string; createdAt: Date; updatedAt: Date; expiresAt?: Date;
  embeddings?: number[]; relatedMemoryIds: string[]; metadata?: Record<string, unknown>;
}
export interface MemoryPage { memories: Memory[]; totalCount: number; page: number; size: number; totalPages: number; }
export interface SearchQuery {
  query: string; tags?: string[]; status?: MemoryStatus; trustLevelMin?: TrustLevel;
  createdAfter?: Date; createdBefore?: Date; limit?: number; offset?: number;
}
export interface SearchResponse {
  memories: Memory[]; totalCount: number; limit: number; offset: number;
  relevanceScores?: Record<string, number>;
}
export interface ConflictReport {
  id: string; agentId?: string; memoryIds: string[]; conflictType: ConflictType | string;
  description: string; severity: string; status?: string; similarityScore?: number;
  evidence?: Record<string, unknown>; suggestedResolution?: string; reportedAt?: Date;
  resolvedAt?: Date; resolutionMethod?: string; metadata?: Record<string, unknown>;
}
export interface ConflictResolution {
  conflictId: string; status: string; strategy: string; retainedMemoryId?: string;
  supersededMemoryId?: string; resolvedAt?: Date; description?: string;
}
export interface RepairRequest {
  id: string; jobId?: string; memoryId: string; workspaceId?: number; agentId?: string;
  repairType: string; description: string; proposedContent?: string; evidenceReferences: string[];
  priority: string; requestedAt?: Date; completedAt?: Date; status: string; strategy?: string;
  result?: Record<string, unknown>;
}
export interface MemoryHistory {
  memoryId: string; version: number; content: string; status: MemoryStatus | string;
  changedBy: string; changeReason: string; changedAt: Date; previousVersion?: number;
  metadata?: Record<string, unknown>;
}
export interface VerificationResult {
  memoryId: string; verificationMethod: VerificationMethod | string; isValid: boolean;
  confidence: number; details?: Record<string, unknown>; verifiedAt: Date;
}
export interface MemoryTrustAssessment {
  memoryId: string; trustScore: number; trustLevel: TrustLevel | string;
  factors?: Record<string, number>; verificationResults?: Array<Record<string, unknown>>;
  assessedAt: Date; assessmentValidUntil?: Date; assessmentNotes?: string;
}
export interface AuthResponse {
  userId?: string; username?: string; email?: string; accessToken?: string; refreshToken?: string;
  tokenType?: string; expiresIn?: number; role?: string;
  user?: { id: string; email: string; name: string; role?: string; [key: string]: unknown };
}
export interface APIError { message: string; code?: string; statusCode?: number; responseBody?: string; }
export interface ValidationErrorDetails { field?: string; }
export interface NotFoundErrorDetails { resourceType: string; resourceId: string; }
export interface ConflictErrorDetails { conflictId?: string; affectedMemories?: string[]; }
export interface RateLimitErrorDetails { retryAfter?: number; }
