'use client';

import { useRouter } from 'next/navigation';
import { createContext, ReactNode, useContext, useState } from 'react';
import { useCurrentUser } from '@/api/hooks';
import { User } from '@/types';

interface AuthContextType {
  user: User | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [loggedOut, setLoggedOut] = useState(false);
  const { data: currentUser, isLoading } = useCurrentUser();
  const user = loggedOut ? null : (currentUser ?? null);

  const logout = async () => {
    const result = await fetch('/api/v1/auth/logout', { method: 'POST' });
    if (!result.ok) {
      window.alert('Unable to sign out. Please retry.');
      return;
    }
    localStorage.removeItem('memorytrust_spring_access_token');
    setLoggedOut(true);
    if (typeof window !== 'undefined') {
      router.push('/auth/login');
    }
  };

  const value: AuthContextType = {
    user,
    isLoading,
    isAuthenticated: user !== null,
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
