/**
 * Event definitions for MemoryTrust Kafka events.
 */

export enum EventType {
  MEMORY_CANDIDATE_RECEIVED = "MemoryCandidateReceived",
  MEMORY_CREATED = "MemoryCreated",
  MEMORY_VERIFIED = "MemoryVerified",
  MEMORY_CONFLICT_DETECTED = "MemoryConflictDetected",
  MEMORY_QUARANTINED = "MemoryQuarantined",
  MEMORY_TRUST_UPDATED = "MemoryTrustUpdated",
  MEMORY_EXPIRED = "MemoryExpired",
  MEMORY_REPAIR_REQUESTED = "MemoryRepairRequested",
  MEMORY_REPAIR_COMPLETED = "MemoryRepairCompleted",
  MEMORY_DELETION_REQUESTED = "MemoryDeletionRequested",
  MEMORY_DELETION_COMPLETED = "MemoryDeletionCompleted",
  SECURITY_INCIDENT_DETECTED = "SecurityIncidentDetected",
}

export enum ConflictType {
  CONTRADICTION = "CONTRADICTION",
  SUPERSESSION = "SUPERSESSION",
  POISONING = "POISONING",
  TEMPORAL_VIOLATION = "TEMPORAL_VIOLATION",
  AUTHORIZATION_BREACH = "AUTHORIZATION_BREACH",
  UNDETERMINED = "UNDETERMINED",
}

export enum QuarantineReason {
  SUSPECTED_POISONING = "SUSPECTED_POISONING",
  AUTHORIZATION_FAILURE = "AUTHORIZATION_FAILURE",
  INTEGRITY_VIOLATION = "INTEGRITY_VIOLATION",
  ANOMALY_DETECTED = "ANOMALY_DETECTED",
}

export enum RepairType {
  VERIFY = "VERIFY",
  RESTORE = "RESTORE",
  SUPERSEDE = "SUPERSEDE",
  UPDATE = "UPDATE",
}

export enum IncidentType {
  UNAUTHORIZED_ACCESS = "UNAUTHORIZED_ACCESS",
  POISONING_ATTEMPT = "POISONING_ATTEMPT",
  DATA_BREACH = "DATA_BREACH",
  ANOMALY = "ANOMALY",
}

export enum Severity {
  CRITICAL = "CRITICAL",
  HIGH = "HIGH",
  MEDIUM = "MEDIUM",
  LOW = "LOW",
}

export enum Priority {
  LOW = "LOW",
  MEDIUM = "MEDIUM",
  HIGH = "HIGH",
  CRITICAL = "CRITICAL",
}

export enum TrustLevel {
  CRITICAL = "CRITICAL",
  HIGH = "HIGH",
  MEDIUM = "MEDIUM",
  LOW = "LOW",
  UNKNOWN = "UNKNOWN",
}

export interface Source {
  id: string;
  type: string;
  url?: string;
  metadata?: Record<string, unknown>;
}

export interface MemoryCandidateReceived {
  eventId: string;
  eventType: EventType.MEMORY_CANDIDATE_RECEIVED;
  timestamp: string;
  memoryId: string;
  agentId: string;
  content: string;
  source: Source;
  metadata?: Record<string, unknown>;
}

export interface MemoryCreated {
  eventId: string;
  eventType: EventType.MEMORY_CREATED;
  timestamp: string;
  memoryId: string;
  agentId: string;
  content: string;
  trustLevel: TrustLevel;
  tags?: string[];
}

export interface MemoryVerified {
  eventId: string;
  eventType: EventType.MEMORY_VERIFIED;
  timestamp: string;
  memoryId: string;
  trustScore: number;
  verificationMethod: string;
  isValid: boolean;
}

export interface MemoryConflictDetected {
  eventId: string;
  eventType: EventType.MEMORY_CONFLICT_DETECTED;
  timestamp: string;
  conflictId: string;
  agentId: string;
  memoryIds: string[];
  conflictType: ConflictType;
  severity: Severity;
  description: string;
}

export interface MemoryQuarantined {
  eventId: string;
  eventType: EventType.MEMORY_QUARANTINED;
  timestamp: string;
  memoryId: string;
  quarantineReason: QuarantineReason;
  reason?: string;
}

export interface MemoryTrustUpdated {
  eventId: string;
  eventType: EventType.MEMORY_TRUST_UPDATED;
  timestamp: string;
  memoryId: string;
  previousTrustLevel: TrustLevel;
  newTrustLevel: TrustLevel;
  trustScore: number;
  factors?: Record<string, number>;
}

export interface MemoryExpired {
  eventId: string;
  eventType: EventType.MEMORY_EXPIRED;
  timestamp: string;
  memoryId: string;
  expirationReason?: string;
}

export interface MemoryRepairRequested {
  eventId: string;
  eventType: EventType.MEMORY_REPAIR_REQUESTED;
  timestamp: string;
  repairRequestId: string;
  memoryId: string;
  agentId: string;
  repairType: string;
  priority: Priority;
}

export interface MemoryRepairCompleted {
  eventId: string;
  eventType: EventType.MEMORY_REPAIR_COMPLETED;
  timestamp: string;
  repairRequestId: string;
  memoryId: string;
  success: boolean;
  result?: Record<string, unknown>;
}

export interface MemoryDeletionRequested {
  eventId: string;
  eventType: EventType.MEMORY_DELETION_REQUESTED;
  timestamp: string;
  memoryId: string;
  reason: string;
  requestedBy?: string;
}

export interface MemoryDeletionCompleted {
  eventId: string;
  eventType: EventType.MEMORY_DELETION_COMPLETED;
  timestamp: string;
  memoryId: string;
  deletedFrom?: string[];
}

export interface SecurityIncidentDetected {
  eventId: string;
  eventType: EventType.SECURITY_INCIDENT_DETECTED;
  timestamp: string;
  incidentId: string;
  incidentType: IncidentType;
  severity: Severity;
  description: string;
  affectedMemories?: string[];
}

export type MemoryTrustEvent =
  | MemoryCandidateReceived
  | MemoryCreated
  | MemoryVerified
  | MemoryConflictDetected
  | MemoryQuarantined
  | MemoryTrustUpdated
  | MemoryExpired
  | MemoryRepairRequested
  | MemoryRepairCompleted
  | MemoryDeletionRequested
  | MemoryDeletionCompleted
  | SecurityIncidentDetected;
