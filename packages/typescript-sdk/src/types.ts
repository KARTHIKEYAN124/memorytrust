/**
 * Type definitions for the MemoryTrust SDK.
 */

export enum MemoryStatus {
  CANDIDATE = "CANDIDATE",
  VALIDATING = "VALIDATING",
  REJECTED = "REJECTED",
  ACTIVE = "ACTIVE",
  CONTESTED = "CONTESTED",
  SUPERSEDED = "SUPERSEDED",
  EXPIRED = "EXPIRED",
  REPAIR_PENDING = "REPAIR_PENDING",
  DELETION_PENDING = "DELETION_PENDING",
  DELETED = "DELETED",
}

export enum TrustLevel {
  CRITICAL = "CRITICAL",
  HIGH = "HIGH",
  MEDIUM = "MEDIUM",
  LOW = "LOW",
  UNKNOWN = "UNKNOWN",
}

export enum ConflictType {
  CONTRADICTION = "CONTRADICTION",
  SUPERSESSION = "SUPERSESSION",
  POISONING = "POISONING",
  TEMPORAL_VIOLATION = "TEMPORAL_VIOLATION",
  AUTHORIZATION_BREACH = "AUTHORIZATION_BREACH",
  UNDETERMINED = "UNDETERMINED",
}

export enum VerificationMethod {
  CHECKSUM = "CHECKSUM",
  CRYPTOGRAPHIC = "CRYPTOGRAPHIC",
  WITNESS = "WITNESS",
  SOURCE_VALIDATION = "SOURCE_VALIDATION",
  TEMPORAL_CONSISTENCY = "TEMPORAL_CONSISTENCY",
  PATTERN_ANALYSIS = "PATTERN_ANALYSIS",
}

export interface Provenance {
  sourceId: string;
  sourceType: string;
  sourceUrl?: string;
  capturedAt: Date;
  capturedBy: string;
  checksum: string;
  metadata?: Record<string, unknown>;
}

export interface Memory {
  id: string;
  agentId: string;
  content: string;
  tags: string[];
  provenance: Provenance;
  status: MemoryStatus;
  trustLevel: TrustLevel;
  createdAt: Date;
  updatedAt: Date;
  expiresAt?: Date;
  embeddings?: number[];
  relatedMemoryIds: string[];
  metadata?: Record<string, unknown>;
}

export interface MemoryTrustAssessment {
  memoryId: string;
  trustScore: number;
  trustLevel: TrustLevel;
  factors?: Record<string, number>;
  verificationResults?: Array<Record<string, unknown>>;
  assessedAt: Date;
  assessmentValidUntil: Date;
  assessmentNotes?: string;
}

export interface ConflictReport {
  id: string;
  agentId: string;
  memoryIds: string[];
  conflictType: ConflictType;
  description: string;
  severity: string;
  evidence?: Record<string, unknown>;
  suggestedResolution?: string;
  reportedAt: Date;
  resolvedAt?: Date;
  resolutionMethod?: string;
  metadata?: Record<string, unknown>;
}

export interface RepairRequest {
  id: string;
  memoryId: string;
  agentId: string;
  repairType: string;
  description: string;
  proposedContent?: string;
  evidenceReferences: string[];
  priority: string;
  requestedAt: Date;
  completedAt?: Date;
  status: string;
  result?: Record<string, unknown>;
}

export interface MemoryHistory {
  memoryId: string;
  version: number;
  content: string;
  status: MemoryStatus;
  changedBy: string;
  changeReason: string;
  changedAt: Date;
  previousVersion?: number;
  metadata?: Record<string, unknown>;
}

export interface VerificationResult {
  memoryId: string;
  verificationMethod: VerificationMethod;
  isValid: boolean;
  confidence: number;
  details?: Record<string, unknown>;
  verifiedAt: Date;
}

export interface SearchQuery {
  query: string;
  tags?: string[];
  status?: MemoryStatus;
  trustLevelMin?: TrustLevel;
  createdAfter?: Date;
  createdBefore?: Date;
  limit?: number;
  offset?: number;
}

export interface SearchResponse {
  memories: Memory[];
  totalCount: number;
  limit: number;
  offset: number;
  relevanceScores?: Record<string, number>;
}

export interface APIError {
  message: string;
  code?: string;
  statusCode?: number;
  responseBody?: string;
}

export interface ValidationErrorDetails {
  field?: string;
}

export interface NotFoundErrorDetails {
  resourceType: string;
  resourceId: string;
}

export interface ConflictErrorDetails {
  conflictId?: string;
  affectedMemories?: string[];
}

export interface RateLimitErrorDetails {
  retryAfter?: number;
}
