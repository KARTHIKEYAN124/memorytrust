import axios, { AxiosError, AxiosInstance } from 'axios';
import { redirect } from 'next/navigation';

export class ApiClient {
  private client: AxiosInstance;
  private baseURL: string;

  constructor() {
    this.baseURL = process.env.NEXT_PUBLIC_API_URL || '';

    this.client = axios.create({
      baseURL: this.baseURL,
      withCredentials: !process.env.NEXT_PUBLIC_API_URL,
      timeout: parseInt(process.env.NEXT_PUBLIC_API_TIMEOUT || '30000', 10),
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
    });

    this.client.interceptors.request.use((config) => {
      if (process.env.NEXT_PUBLIC_API_URL) {
        const token = localStorage.getItem('memorytrust_spring_access_token');
        if (token) config.headers.Authorization = `Bearer ${token}`;
      }
      return config;
    });

    // Response interceptor - handle errors
    this.client.interceptors.response.use(
      (response) => response,
      (error: AxiosError) => {
        if (
          error.response?.status === 401 &&
          typeof window !== 'undefined' &&
          !error.config?.url?.includes('/api/v1/auth/') &&
          window.location.pathname !== '/' &&
          !window.location.pathname.startsWith('/auth/')
        ) {
          // Clear auth and redirect to login
          if (typeof window !== 'undefined') {
            redirect('/auth/login');
          }
        }
        return Promise.reject(error);
      }
    );
  }

  get<T = any>(url: string, config?: any) {
    return this.client.get<T>(url, config);
  }

  post<T = any>(url: string, data?: any, config?: any) {
    return this.client.post<T>(url, data, config);
  }

  put<T = any>(url: string, data?: any, config?: any) {
    return this.client.put<T>(url, data, config);
  }

  patch<T = any>(url: string, data?: any, config?: any) {
    return this.client.patch<T>(url, data, config);
  }

  delete<T = any>(url: string, config?: any) {
    return this.client.delete<T>(url, config);
  }
}

export const apiClient = new ApiClient();
