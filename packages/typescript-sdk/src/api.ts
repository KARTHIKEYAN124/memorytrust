/**
 * HTTP API client for MemoryTrust.
 */

import axios, {
  AxiosClient,
  AxiosError,
  AxiosInstance,
  AxiosRequestConfig,
} from "axios";

export interface APIClientConfig {
  baseURL: string;
  apiKey: string;
  timeout?: number;
  maxRetries?: number;
  callsPerMinute?: number;
}

export interface APIResponse<T> {
  data: T;
  status: number;
  statusText: string;
}

/**
 * Simple rate limiter for API calls.
 */
class RateLimiter {
  private minInterval: number;
  private lastCallTime: number = 0;

  constructor(callsPerMinute: number = 60) {
    this.minInterval = (60 * 1000) / callsPerMinute; // Convert to milliseconds
  }

  async waitIfNeeded(): Promise<void> {
    const elapsed = Date.now() - this.lastCallTime;
    if (elapsed < this.minInterval) {
      await new Promise((resolve) =>
        setTimeout(resolve, this.minInterval - elapsed)
      );
    }
    this.lastCallTime = Date.now();
  }
}

/**
 * HTTP API client for MemoryTrust API.
 */
export class APIClient {
  private client: AxiosInstance;
  private rateLimiter: RateLimiter;
  private maxRetries: number;

  constructor(config: APIClientConfig) {
    if (!config.baseURL) {
      throw new Error("baseURL is required");
    }
    if (!config.apiKey) {
      throw new Error("apiKey is required");
    }

    this.maxRetries = config.maxRetries || 3;
    this.rateLimiter = new RateLimiter(config.callsPerMinute || 60);

    this.client = axios.create({
      baseURL: config.baseURL.replace(/\/$/, ""),
      timeout: (config.timeout || 30) * 1000,
      headers: {
        Authorization: `Bearer ${config.apiKey}`,
        "User-Agent": "memorytrust-typescript-sdk/1.0",
        "Content-Type": "application/json",
      },
    });

    // Add retry interceptor
    this.setupRetryInterceptor();
  }

  private setupRetryInterceptor(): void {
    this.client.interceptors.response.use(
      (response) => response,
      async (error: AxiosError) => {
        const config = error.config as AxiosRequestConfig & { retryCount?: number };

        if (!config.retryCount) {
          config.retryCount = 0;
        }

        // Don't retry if we've exceeded max retries or it's a client error
        if (config.retryCount! >= this.maxRetries || (error.response?.status || 500) < 500) {
          return Promise.reject(error);
        }

        config.retryCount!++;

        // Exponential backoff: 1s, 2s, 4s, 8s, etc.
        const delay = Math.min(1000 * Math.pow(2, config.retryCount! - 1), 10000);
        await new Promise((resolve) => setTimeout(resolve, delay));

        return this.client(config);
      }
    );
  }

  async get<T>(
    endpoint: string,
    params?: Record<string, unknown>
  ): Promise<APIResponse<T>> {
    await this.rateLimiter.waitIfNeeded();

    try {
      const response = await this.client.get<T>(`/api/v1${endpoint}`, { params });
      return {
        data: response.data,
        status: response.status,
        statusText: response.statusText,
      };
    } catch (error) {
      this.handleError(error);
      throw error;
    }
  }

  async post<T>(
    endpoint: string,
    data?: Record<string, unknown>,
    params?: Record<string, unknown>
  ): Promise<APIResponse<T>> {
    await this.rateLimiter.waitIfNeeded();

    try {
      const response = await this.client.post<T>(`/api/v1${endpoint}`, data, {
        params,
      });
      return {
        data: response.data,
        status: response.status,
        statusText: response.statusText,
      };
    } catch (error) {
      this.handleError(error);
      throw error;
    }
  }

  async patch<T>(
    endpoint: string,
    data?: Record<string, unknown>,
    params?: Record<string, unknown>
  ): Promise<APIResponse<T>> {
    await this.rateLimiter.waitIfNeeded();

    try {
      const response = await this.client.patch<T>(`/api/v1${endpoint}`, data, {
        params,
      });
      return {
        data: response.data,
        status: response.status,
        statusText: response.statusText,
      };
    } catch (error) {
      this.handleError(error);
      throw error;
    }
  }

  async delete<T>(
    endpoint: string,
    data?: Record<string, unknown>,
    params?: Record<string, unknown>
  ): Promise<APIResponse<T>> {
    await this.rateLimiter.waitIfNeeded();

    try {
      const response = await this.client.delete<T>(`/api/v1${endpoint}`, {
        data,
        params,
      });
      return {
        data: response.data,
        status: response.status,
        statusText: response.statusText,
      };
    } catch (error) {
      this.handleError(error);
      throw error;
    }
  }

  private handleError(error: unknown): void {
    if (axios.isAxiosError(error)) {
      const status = error.response?.status;
      const responseBody = error.response?.data;

      switch (status) {
        case 429:
          const retryAfter = error.response?.headers["retry-after"];
          const errorMessage = `Rate limit exceeded. Retry after ${retryAfter || "unknown"} seconds`;
          throw new Error(errorMessage);
        case 404:
          throw new Error(`Resource not found: ${responseBody}`);
        case 409:
          throw new Error("Memory conflict detected");
        case 400:
        case 422:
          throw new Error(`Validation error: ${JSON.stringify(responseBody)}`);
        default:
          if (status && status >= 500) {
            throw new Error(`Server error (${status}): ${responseBody}`);
          }
          throw error;
      }
    }
    throw error;
  }

  close(): void {
    // Axios doesn't require explicit cleanup, but we provide this for API consistency
  }
}
