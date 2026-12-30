// User Types
export interface User {
  id: string;
  email: string;
  name: string;
  avatar?: string;
  role: 'admin' | 'user' | 'viewer';
  createdAt: string;
  updatedAt: string;
}

export interface AuthResponse {
  token: string;
  user: User;
  expiresIn: number;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  name: string;
  confirmPassword: string;
}

// Memory Types
export interface Memory {
  id: string;
  content: string;
  source: string;
  sourceType: 'user' | 'agent' | 'system' | 'external';
  status:
    | 'active'
    | 'contested'
    | 'quarantined'
    | 'superseded'
    | 'expired'
    | 'repair_pending'
    | 'deletion_pending'
    | 'deleted';
  trustScore: number;
  confidenceScore: number;
  createdAt: string;
  updatedAt: string;
  expiresAt?: string;
  tags: string[];
  metadata?: Record<string, unknown>;
  agentId?: string;
  conversationId?: string;
  provenance: Provenance;
  versions: MemoryVersion[];
  conflicts?: MemoryConflict[];
  repairInfo?: RepairInfo;
}

export interface Provenance {
  sourceAgent?: string;
  sourceUser?: string;
  sourceType: string;
  timestamp: string;
  verificationStatus: 'verified' | 'unverified' | 'disputed';
  verificationMethod?: string;
  chainOfCustody: ChainEntry[];
}

export interface ChainEntry {
  timestamp: string;
  actor: string;
  action: string;
  details?: string;
}

export interface MemoryVersion {
  id: string;
  memoryId: string;
  version: number;
  content: string;
  changeReason?: string;
  createdAt: string;
  createdBy: string;
}

export interface MemoryConflict {
  id: string;
  primaryMemoryId: string;
  conflictingMemoryId: string;
  conflictType: 'contradiction' | 'temporal_overlap' | 'source_mismatch' | 'value_divergence';
  severity: 'low' | 'medium' | 'high' | 'critical';
  description: string;
  suggestedResolution?: string;
  status: 'open' | 'resolved' | 'dismissed' | 'merged';
  createdAt: string;
  resolvedAt?: string;
}

export interface RepairInfo {
  repairId: string;
  status: 'pending' | 'in_progress' | 'completed' | 'failed';
  strategy: string;
  startedAt: string;
  completedAt?: string;
  result?: string;
}

export interface MemorySearchParams {
  query?: string;
  status?: Memory['status'][];
  sourceType?: Memory['sourceType'][];
  tags?: string[];
  trustScoreMin?: number;
  trustScoreMax?: number;
  dateFrom?: string;
  dateTo?: string;
  agentId?: string;
  sortBy?: 'relevance' | 'createdAt' | 'trustScore' | 'updatedAt';
  sortOrder?: 'asc' | 'desc';
  page?: number;
  limit?: number;
}

export interface MemorySearchResult {
  id: string;
  content: string;
  status: Memory['status'];
  trustScore: number;
  source: string;
  sourceType: Memory['sourceType'];
  highlight?: string;
  createdAt: string;
}

// Dashboard Types
export interface DashboardMetrics {
  totalMemories: number;
  activeMemories: number;
  quarantinedMemories: number;
  conflictingMemories: number;
  systemHealth: number;
  avgTrustScore: number;
  memoryTrend: TrendData[];
  trustScoreDistribution: DistributionData[];
  sourceDistribution: SourceData[];
  statusBreakdown: StatusBreakdown[];
  recentConflicts: MemoryConflict[];
  topAgents: AgentMetrics[];
}

export interface TrendData {
  timestamp: string;
  count: number;
  conflicts: number;
  quarantined: number;
}

export interface DistributionData {
  range: string;
  count: number;
  percentage: number;
}

export interface SourceData {
  source: string;
  count: number;
  percentage: number;
  trustScore: number;
}

export interface StatusBreakdown {
  status: Memory['status'];
  count: number;
  percentage: number;
}

export interface AgentMetrics {
  agentId: string;
  agentName: string;
  memoriesCreated: number;
  avgTrustScore: number;
  conflictRate: number;
  lastActive: string;
}

// Conflict Resolution Types
export interface ConflictResolutionRequest {
  conflictId: string;
  resolution: 'merge' | 'keep_primary' | 'keep_conflicting' | 'manual_edit';
  mergedContent?: string;
  reason?: string;
}

export interface QuarantineDecision {
  memoryId: string;
  decision: 'restore' | 'delete' | 'repair' | 'investigate';
  reason?: string;
  restoreReason?: string;
}

// Security Types
export interface SecurityIncident {
  id: string;
  type: 'access_violation' | 'poison_attempt' | 'unauthorized_modification' | 'anomaly' | 'threshold_breach';
  severity: 'low' | 'medium' | 'high' | 'critical';
  description: string;
  affectedMemories: string[];
  source?: string;
  timestamp: string;
  resolved: boolean;
  resolvedAt?: string;
  resolution?: string;
}

export interface SecurityEvent {
  id: string;
  timestamp: string;
  eventType: string;
  severity: string;
  details: string;
  userId?: string;
  ipAddress?: string;
  userAgent?: string;
}

// Repair Workflow Types
export interface RepairWorkflow {
  id: string;
  status: 'pending' | 'in_progress' | 'completed' | 'failed' | 'cancelled';
  memoryId: string;
  strategy: 'validation' | 'fusion' | 'historical_recovery' | 'consensus' | 'manual_review';
  startedAt: string;
  completedAt?: string;
  progress: number;
  steps: RepairStep[];
  result?: {
    success: boolean;
    message: string;
    recommendation: string;
  };
}

export interface RepairStep {
  id: string;
  name: string;
  status: 'pending' | 'in_progress' | 'completed' | 'failed' | 'skipped';
  startedAt?: string;
  completedAt?: string;
  details?: string;
}

// Graph Types
export interface KnowledgeGraph {
  nodes: GraphNode[];
  edges: GraphEdge[];
}

export interface GraphNode {
  id: string;
  label: string;
  type: 'memory' | 'entity' | 'concept' | 'agent' | 'source';
  data: {
    memoryId?: string;
    entity?: string;
    concept?: string;
    agentId?: string;
    sourceId?: string;
    trustScore?: number;
    metadata?: Record<string, unknown>;
  };
  position?: {
    x: number;
    y: number;
  };
}

export interface GraphEdge {
  id: string;
  source: string;
  target: string;
  type: 'references' | 'conflicts_with' | 'created_by' | 'related_to' | 'supersedes';
  data?: {
    weight?: number;
    metadata?: Record<string, unknown>;
  };
}

// Agent Management Types
export interface Agent {
  id: string;
  name: string;
  status: 'active' | 'inactive' | 'suspended';
  description?: string;
  apiKey: string;
  memoriesCount: number;
  avgTrustScore: number;
  lastActivity: string;
  createdAt: string;
  config?: Record<string, unknown>;
  permissions?: string[];
}

export interface AgentActivity {
  timestamp: string;
  action: 'memory_created' | 'memory_updated' | 'memory_queried' | 'conflict_detected';
  details: string;
  memoryId?: string;
}

// Pagination Types
export interface PaginationParams {
  page: number;
  limit: number;
}

export interface PaginatedResponse<T> {
  data: T[];
  total: number;
  page: number;
  limit: number;
  totalPages: number;
}

// API Response Types
export interface ApiResponse<T> {
  success: boolean;
  data?: T;
  error?: {
    code: string;
    message: string;
    details?: string;
  };
  timestamp: string;
}

export interface ValidationError {
  field: string;
  message: string;
}

// Settings Types
export interface UserSettings {
  userId: string;
  theme: 'light' | 'dark' | 'auto';
  notifications: NotificationSettings;
  privacy: PrivacySettings;
  display: DisplaySettings;
}

export interface NotificationSettings {
  emailNotifications: boolean;
  conflictAlerts: boolean;
  securityAlerts: boolean;
  dailyDigest: boolean;
}

export interface PrivacySettings {
  shareAnalytics: boolean;
  dataRetention: 'month' | 'quarter' | 'year' | 'never';
  allowExternalSharing: boolean;
}

export interface DisplaySettings {
  itemsPerPage: number;
  compactMode: boolean;
  expandedGraphView: boolean;
}
