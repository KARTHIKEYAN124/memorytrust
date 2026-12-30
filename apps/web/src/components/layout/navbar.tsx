'use client';

import clsx from 'clsx';
import { Bell, LogOut, Menu, Settings, X } from 'lucide-react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useState } from 'react';
import { Button } from '@/components/ui/button';
import { useAuth } from '@/lib/auth-context';

export function Navbar() {
  const pathname = usePathname();
  const router = useRouter();
  const { user, logout } = useAuth();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const links = [
    { href: '/dashboard', label: 'Dashboard', icon: '📊' },
    { href: '/memories', label: 'Memories', icon: '🧠' },
    { href: '/conflicts', label: 'Conflicts', icon: '⚡' },
    { href: '/quarantine', label: 'Quarantine', icon: '🚫' },
    { href: '/repair-center', label: 'Repair', icon: '🔧' },
    { href: '/memory-graph', label: 'Graph', icon: '🌐' },
    { href: '/agents', label: 'Agents', icon: '🤖' },
    { href: '/security', label: 'Security', icon: '🔒' },
  ];

  if (pathname?.startsWith('/auth/')) {
    return null;
  }

  return (
    <nav className="sticky top-0 z-40 bg-white border-b border-slate-200 shadow-sm">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex justify-between items-center h-16">
          {/* Logo */}
          <Link href="/dashboard" className="flex items-center gap-2">
            <div className="w-8 h-8 bg-gradient-to-br from-primary-600 to-primary-700 rounded-lg flex items-center justify-center">
              <span className="text-white font-bold">MT</span>
            </div>
            <span className="font-bold text-slate-900 hidden sm:inline">MemoryTrust</span>
          </Link>

          {/* Desktop Navigation */}
          <div className="hidden lg:flex items-center gap-1">
            {links.map((link) => (
              <Link
                key={link.href}
                href={link.href}
                className={clsx(
                  'px-3 py-2 rounded-lg text-sm font-medium transition-colors',
                  pathname === link.href ? 'bg-primary-50 text-primary-700' : 'text-slate-600 hover:bg-slate-100'
                )}
              >
                <span className="mr-1">{link.icon}</span>
                {link.label}
              </Link>
            ))}
          </div>

          {/* Right side */}
          <div className="flex items-center gap-4">
            <button
              aria-label="Security incidents"
              onClick={() => router.push('/security')}
              className="p-2 hover:bg-slate-100 rounded-lg transition-colors"
            >
              <Bell size={20} className="text-slate-600" />
            </button>

            {user && (
              <div className="flex items-center gap-2 pl-4 border-l border-slate-200">
                <div className="hidden sm:block text-right">
                  <p className="text-sm font-medium text-slate-900">{user.name}</p>
                  <p className="text-xs text-slate-600">{user.role}</p>
                </div>
                <div className="w-8 h-8 bg-gradient-to-br from-primary-500 to-primary-600 rounded-full flex items-center justify-center">
                  <span className="text-white font-semibold text-xs">{user.name.charAt(0)}</span>
                </div>
              </div>
            )}

            <div className="hidden sm:flex items-center gap-2">
              <Link href="/settings">
                <Button variant="ghost" size="sm">
                  <Settings size={18} />
                </Button>
              </Link>
              <Button variant="ghost" size="sm" aria-label="Log out" onClick={logout}>
                <LogOut size={18} />
              </Button>
            </div>

            {/* Mobile menu button */}
            <button
              className="lg:hidden p-2 hover:bg-slate-100 rounded-lg"
              onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
            >
              {mobileMenuOpen ? <X size={24} /> : <Menu size={24} />}
            </button>
          </div>
        </div>

        {/* Mobile Navigation */}
        {mobileMenuOpen && (
          <div className="lg:hidden pb-4 space-y-1">
            {links.map((link) => (
              <Link
                key={link.href}
                href={link.href}
                onClick={() => setMobileMenuOpen(false)}
                className={clsx(
                  'block px-3 py-2 rounded-lg text-sm font-medium transition-colors',
                  pathname === link.href ? 'bg-primary-50 text-primary-700' : 'text-slate-600 hover:bg-slate-100'
                )}
              >
                <span className="mr-2">{link.icon}</span>
                {link.label}
              </Link>
            ))}
            <div className="pt-4 border-t border-slate-200 space-y-2">
              <Link
                href="/settings"
                className="block px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100"
                onClick={() => setMobileMenuOpen(false)}
              >
                <Settings size={18} className="inline mr-2" />
                Settings
              </Link>
              <button
                onClick={() => {
                  logout();
                  setMobileMenuOpen(false);
                }}
                className="w-full text-left px-3 py-2 rounded-lg text-sm font-medium text-danger-600 hover:bg-danger-50"
              >
                <LogOut size={18} className="inline mr-2" />
                Logout
              </button>
            </div>
          </div>
        )}
      </div>
    </nav>
  );
}
