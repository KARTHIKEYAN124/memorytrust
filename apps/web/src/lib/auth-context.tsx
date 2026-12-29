'use client';

import { ReactNode, createContext, useContext, useEffect, useState } from 'react';
import Cookies from 'js-cookie';
import { User } from '@/types';
import { useCurrentUser } from '@/api/hooks';

interface AuthContextType {
  user: User | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const { data: currentUser } = useCurrentUser();

  useEffect(() => {
    const token = Cookies.get(process.env.NEXT_PUBLIC_JWT_STORAGE_KEY || 'memorytrust_token');
    if (token && currentUser) {
      setUser(currentUser);
    }
    setIsLoading(false);
  }, [currentUser]);

  const logout = () => {
    Cookies.remove(process.env.NEXT_PUBLIC_JWT_STORAGE_KEY || 'memorytrust_token');
    setUser(null);
    if (typeof window !== 'undefined') {
      window.location.href = '/auth/login';
    }
  };

  const value: AuthContextType = {
    user,
    isLoading,
    isAuthenticated: !!user,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
