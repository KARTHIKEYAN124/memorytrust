/** Axios transport for Spring (`/api/v1`) and the session-cookie demo. */
import axios, { AxiosError, AxiosInstance, AxiosRequestConfig } from "axios";

export interface APIClientConfig {
  baseURL?: string;
  baseUrl?: string;
  apiUrl?: string;
  apiKey?: string;
  sessionToken?: string;
  demo?: boolean;
  timeout?: number;
  maxRetries?: number;
  callsPerMinute?: number;
  /** Useful for a custom adapter or mocked transport in tests. */
  adapter?: AxiosRequestConfig["adapter"];
}

export interface APIResponse<T> { data: T; status: number; statusText: string; }

export class APIError extends Error {
  constructor(message: string, public readonly statusCode?: number, public readonly responseBody?: unknown) {
    super(message);
    this.name = "APIError";
  }
}

export class APIClient {
  private client: AxiosInstance;
  private rateLimit: number;
  private lastCall = 0;
  private maxRetries: number;

  constructor(config: APIClientConfig) {
    const baseURL = config.baseURL ?? config.baseUrl ?? config.apiUrl;
    if (!baseURL) throw new Error("baseURL, baseUrl, or apiUrl is required");
    this.maxRetries = config.maxRetries ?? 3;
    this.rateLimit = 60000 / (config.callsPerMinute ?? 60);
    this.client = axios.create({
      baseURL: baseURL.replace(/\/$/, ""),
      timeout: (config.timeout ?? 30) * 1000,
      adapter: config.adapter,
      withCredentials: true,
      headers: {
        ...(config.apiKey ? { Authorization: `Bearer ${config.apiKey}` } : {}),
        ...(config.sessionToken ? { Cookie: `memorytrust_token=${config.sessionToken}` } : {}),
        "Content-Type": "application/json",
      },
    });
  }

  private async throttle(): Promise<void> {
    const wait = this.rateLimit - (Date.now() - this.lastCall);
    if (wait > 0) await new Promise((resolve) => setTimeout(resolve, wait));
    this.lastCall = Date.now();
  }

  private async request<T>(method: string, endpoint: string, data?: unknown,
    params?: Record<string, unknown>): Promise<APIResponse<T>> {
    let attempt = 0;
    for (;;) {
      await this.throttle();
      try {
        const response = await this.client.request<unknown>({
          method, url: `/api/v1${endpoint}`, data, params,
          paramsSerializer: { serialize: (value) => new URLSearchParams(
            Object.entries(value as Record<string, unknown>).filter(([, v]) => v !== undefined && v !== null)
              .map(([k, v]) => [k, String(v)])).toString() },
        });
        const setCookie = response.headers["set-cookie"] as string[] | string | undefined;
        const session = (Array.isArray(setCookie) ? setCookie[0] : setCookie)?.match(/memorytrust_token=([^;]*)/)?.[1];
        if (session !== undefined && typeof document === "undefined") {
          if (session) this.client.defaults.headers.common.Cookie = `memorytrust_token=${session}`;
          else delete this.client.defaults.headers.common.Cookie;
        }
        const body = response.data as { success?: boolean; data?: unknown; error?: unknown };
        if (body && typeof body === "object" && body.success === true && "data" in body) {
          return { data: body.data as T, status: response.status, statusText: response.statusText };
        }
        return { data: response.data as T, status: response.status, statusText: response.statusText };
      } catch (error) {
        if (!axios.isAxiosError(error)) throw error;
        const status = error.response?.status;
        const retryable = !status || status >= 500;
        if (retryable && ++attempt < this.maxRetries) {
          await new Promise((resolve) => setTimeout(resolve, Math.min(2 ** (attempt - 1) * 1000, 10000)));
          continue;
        }
        this.handleError(error);
      }
    }
  }

  get<T>(endpoint: string, params?: Record<string, unknown>): Promise<APIResponse<T>> {
    return this.request<T>("GET", endpoint, undefined, params);
  }
  post<T>(endpoint: string, data?: Record<string, unknown>, params?: Record<string, unknown>): Promise<APIResponse<T>> {
    return this.request<T>("POST", endpoint, data, params);
  }
  put<T>(endpoint: string, data?: Record<string, unknown>, params?: Record<string, unknown>): Promise<APIResponse<T>> {
    return this.request<T>("PUT", endpoint, data, params);
  }
  delete<T>(endpoint: string, data?: Record<string, unknown>, params?: Record<string, unknown>): Promise<APIResponse<T>> {
    return this.request<T>("DELETE", endpoint, data, params);
  }

  setAccessToken(token?: string): void {
    if (token) this.client.defaults.headers.common.Authorization = `Bearer ${token}`;
    else delete this.client.defaults.headers.common.Authorization;
  }

  clearSession(): void {
    this.setAccessToken();
    delete this.client.defaults.headers.common.Cookie;
  }

  private handleError(error: AxiosError): never {
    const status = error.response?.status;
    const body = error.response?.data as { error?: { message?: string } | string; message?: string } | undefined;
    const message = typeof body?.error === "object" ? body.error.message : body?.error ?? body?.message ?? error.message;
    if (status === 404) throw new APIError(`Resource not found: ${message}`, status, body);
    if (status === 409) throw new APIError(`Conflict: ${message}`, status, body);
    if (status === 429) throw new APIError(`Rate limit exceeded: ${message}`, status, body);
    if (status && status >= 400 && status < 500) throw new APIError(`API error (${status}): ${message}`, status, body);
    throw new APIError(message || "Request failed", status, body);
  }

  close(): void { /* Axios has no persistent resources to close. */ }
}
