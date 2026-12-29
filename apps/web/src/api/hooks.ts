import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';
import {
  Agent,
  AgentActivity,
  ApiResponse,
  AuthResponse,
  ConflictResolutionRequest,
  DashboardMetrics,
  KnowledgeGraph,
  LoginRequest,
  Memory,
  MemoryConflict,
  MemorySearchParams,
  MemorySearchResult,
  PaginatedResponse,
  QuarantineDecision,
  RegisterRequest,
  RepairWorkflow,
  SecurityIncident,
  User,
  UserSettings,
} from '@/types';
import { apiClient } from './client';

// Auth Hooks
export const useLogin = () => {
  return useMutation({
    mutationFn: async (credentials: LoginRequest) => {
      const { data } = await apiClient.post<ApiResponse<AuthResponse>>('/api/v1/auth/login', credentials);
      if (!data.data?.token) throw new Error('Missing authentication token');
      return data.data;
    },
  });
};

export const useRegister = () => {
  return useMutation({
    mutationFn: async (data: RegisterRequest) => {
      const { data: response } = await apiClient.post<ApiResponse<AuthResponse>>('/api/v1/auth/register', data);
      if (!response.data?.token) throw new Error('Missing authentication token');
      return response.data;
    },
  });
};

export const useCurrentUser = () => {
  return useQuery({
    queryKey: ['user', 'current'],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<User>>('/api/v1/auth/me');
      return data.data;
    },
    enabled: typeof window !== 'undefined',
  });
};

// Dashboard Hooks
export const useDashboardMetrics = () => {
  return useQuery({
    queryKey: ['dashboard', 'metrics'],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<DashboardMetrics>>('/api/v1/dashboard/metrics');
      return data.data;
    },
    refetchInterval: 30000, // Refetch every 30 seconds
  });
};

// Memory Hooks
export const useMemories = (params?: MemorySearchParams) => {
  return useQuery({
    queryKey: ['memories', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<Memory>>>('/api/v1/memories', {
        params,
      });
      return data.data;
    },
  });
};

export const useMemory = (id: string) => {
  return useQuery({
    queryKey: ['memory', id],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<Memory>>(`/api/v1/memories/${id}`);
      return data.data;
    },
    enabled: !!id,
  });
};

export const useSearchMemories = (query: string, options?: Omit<MemorySearchParams, 'query'>) => {
  return useQuery({
    queryKey: ['memories', 'search', query, options],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<MemorySearchResult>>>('/api/v1/memories/search', {
        params: { query, ...options },
      });
      return data.data;
    },
    enabled: !!query && query.length > 2,
  });
};

export const useCreateMemory = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (memory: Partial<Memory>) => {
      const { data } = await apiClient.post<ApiResponse<Memory>>('/api/v1/memories', memory);
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['memories'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'metrics'] });
    },
  });
};

export const useUpdateMemory = (id: string) => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (updates: Partial<Memory>) => {
      const { data } = await apiClient.put<ApiResponse<Memory>>(`/api/v1/memories/${id}`, updates);
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['memory', id] });
      queryClient.invalidateQueries({ queryKey: ['memories'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'metrics'] });
    },
  });
};

export const useDeleteMemory = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (id: string) => {
      await apiClient.delete(`/api/v1/memories/${id}`);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['memories'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'metrics'] });
    },
  });
};

// Conflict Hooks
export const useConflicts = (params?: { page?: number; limit?: number; status?: string }) => {
  return useQuery({
    queryKey: ['conflicts', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<MemoryConflict>>>('/api/v1/conflicts', {
        params,
      });
      return data.data;
    },
  });
};

export const useConflict = (id: string) => {
  return useQuery({
    queryKey: ['conflict', id],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<MemoryConflict>>(`/api/v1/conflicts/${id}`);
      return data.data;
    },
    enabled: !!id,
  });
};

export const useResolveConflict = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (request: ConflictResolutionRequest) => {
      const { data } = await apiClient.post<ApiResponse<MemoryConflict>>(
        `/api/v1/conflicts/${request.conflictId}/resolve`,
        request
      );
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['conflicts'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'metrics'] });
    },
  });
};

// Quarantine Hooks
export const useQuarantinedMemories = (params?: { page?: number; limit?: number }) => {
  return useQuery({
    queryKey: ['memories', 'quarantined', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<Memory>>>('/api/v1/memories/quarantined', {
        params,
      });
      return data.data;
    },
  });
};

export const useQuarantineDecision = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (request: QuarantineDecision) => {
      const { data } = await apiClient.post<ApiResponse<Memory>>(
        `/api/v1/memories/${request.memoryId}/quarantine-decision`,
        request
      );
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['memories', 'quarantined'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'metrics'] });
    },
  });
};

// Repair Hooks
export const useRepairWorkflows = (params?: { page?: number; limit?: number; status?: string }) => {
  return useQuery({
    queryKey: ['repairs', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<RepairWorkflow>>>('/api/v1/repairs', {
        params,
      });
      return data.data;
    },
  });
};

export const useRepairWorkflow = (id: string) => {
  return useQuery({
    queryKey: ['repair', id],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<RepairWorkflow>>(`/api/v1/repairs/${id}`);
      return data.data;
    },
    enabled: !!id,
    refetchInterval: 5000, // Refetch every 5 seconds for active repairs
  });
};

export const useStartRepair = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (data: { memoryId: string; strategy: string }) => {
      const response = await apiClient.post<ApiResponse<RepairWorkflow>>('/api/v1/repairs', data);
      return response.data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['repairs'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'metrics'] });
    },
  });
};

// Knowledge Graph Hooks
export const useKnowledgeGraph = (params?: { memoryIds?: string[]; depth?: number }) => {
  return useQuery({
    queryKey: ['knowledge-graph', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<KnowledgeGraph>>('/api/v1/knowledge-graph', {
        params,
      });
      return data.data;
    },
  });
};

// Agent Hooks
export const useAgents = (params?: { page?: number; limit?: number; status?: string }) => {
  return useQuery({
    queryKey: ['agents', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<Agent>>>('/api/v1/agents', {
        params,
      });
      return data.data;
    },
  });
};

export const useAgent = (id: string) => {
  return useQuery({
    queryKey: ['agent', id],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<Agent>>(`/api/v1/agents/${id}`);
      return data.data;
    },
    enabled: !!id,
  });
};

export const useAgentActivity = (agentId: string, params?: { page?: number; limit?: number }) => {
  return useQuery({
    queryKey: ['agent', agentId, 'activity', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<AgentActivity>>>(
        `/api/v1/agents/${agentId}/activity`,
        { params }
      );
      return data.data;
    },
    enabled: !!agentId,
  });
};

export const useCreateAgent = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (agent: Partial<Agent>) => {
      const { data } = await apiClient.post<ApiResponse<Agent>>('/api/v1/agents', agent);
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['agents'] });
    },
  });
};

export const useUpdateAgent = (id: string) => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (updates: Partial<Agent>) => {
      const { data } = await apiClient.put<ApiResponse<Agent>>(`/api/v1/agents/${id}`, updates);
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['agent', id] });
      queryClient.invalidateQueries({ queryKey: ['agents'] });
    },
  });
};

// Security Hooks
export const useSecurityIncidents = (params?: { page?: number; limit?: number; severity?: string; resolved?: boolean }) => {
  return useQuery({
    queryKey: ['security', 'incidents', params],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<PaginatedResponse<SecurityIncident>>>('/api/v1/security/incidents', {
        params,
      });
      return data.data;
    },
  });
};

export const useResolveSecurityIncident = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (data: { incidentId: string; resolution: string }) => {
      const response = await apiClient.post<ApiResponse<SecurityIncident>>(
        `/api/v1/security/incidents/${data.incidentId}/resolve`,
        { resolution: data.resolution }
      );
      return response.data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['security', 'incidents'] });
    },
  });
};

// Settings Hooks
export const useUserSettings = () => {
  return useQuery({
    queryKey: ['settings', 'user'],
    queryFn: async () => {
      const { data } = await apiClient.get<ApiResponse<UserSettings>>('/api/v1/settings');
      return data.data;
    },
  });
};

export const useUpdateUserSettings = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (settings: Partial<UserSettings>) => {
      const { data } = await apiClient.put<ApiResponse<UserSettings>>('/api/v1/settings', settings);
      return data.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['settings', 'user'] });
    },
  });
};

// Server-Sent Events Hook for Real-time Updates
export const useRealtimeUpdates = (onUpdate: (event: any) => void) => {
  const setupSSE = useCallback(() => {
    if (typeof window === 'undefined') return;

    const token = localStorage.getItem(process.env.NEXT_PUBLIC_JWT_STORAGE_KEY || 'memorytrust_token');
    if (!token) return;

    const eventSource = new EventSource(
      `${process.env.NEXT_PUBLIC_API_URL}${process.env.NEXT_PUBLIC_SSE_ENDPOINT}?token=${token}`
    );

    eventSource.onmessage = (event) => {
      try {
        const data = JSON.parse(event.data);
        onUpdate(data);
      } catch (error) {
        console.error('Failed to parse SSE event:', error);
      }
    };

    eventSource.onerror = () => {
      eventSource.close();
    };

    return () => eventSource.close();
  }, [onUpdate]);

  useQuery({
    queryKey: ['realtime'],
    queryFn: () => {
      const cleanup = setupSSE();
      return cleanup;
    },
    enabled: process.env.NEXT_PUBLIC_SSE_ENABLED === 'true' && process.env.NEXT_PUBLIC_ENABLE_REAL_TIME === 'true',
  });
};
