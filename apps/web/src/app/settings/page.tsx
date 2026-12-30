'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { useUpdateUserSettings, useUserSettings } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Button } from '@/components/ui/button';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { useAuth } from '@/lib/auth-context';

export default function SettingsPage() {
  const { user } = useAuth();
  const router = useRouter();
  const { data: settings, isLoading } = useUserSettings();
  const updateSettings = useUpdateUserSettings();
  const [draft, setFormData] = useState<typeof settings>();
  const formData = draft ?? settings;

  const handleSave = async () => {
    if (formData) {
      await updateSettings.mutateAsync(formData);
    }
  };

  if (isLoading || !user) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
          <div className="animate-pulse space-y-4">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="h-24 bg-slate-200 rounded-lg" />
            ))}
          </div>
        </div>
      </div>
    );
  }

  if (!formData) return <p role="alert">Unable to load settings.</p>;

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <main className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">Settings</h1>
          <p className="text-slate-600">Manage your account and preferences</p>
        </div>

        {/* Profile Section */}
        <Card className="mb-6">
          <CardHeader>
            <CardTitle>Profile Information</CardTitle>
            <CardDescription>Your account details</CardDescription>
          </CardHeader>
          <CardBody>
            <div className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label className="text-sm font-medium text-slate-700">Email</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900">{user.email}</p>
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Full Name</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900">{user.name}</p>
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Role</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900 capitalize">{user.role}</p>
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Joined</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900">
                    {new Date(user.createdAt).toLocaleDateString()}
                  </p>
                </div>
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Display Settings */}
        <Card className="mb-6">
          <CardHeader>
            <CardTitle>Display Settings</CardTitle>
            <CardDescription>Customize your user interface</CardDescription>
          </CardHeader>
          <CardBody>
            <div className="space-y-4">
              <div>
                <label className="text-sm font-medium text-slate-700 mb-2 block">Items Per Page</label>
                <select
                  value={formData?.display?.itemsPerPage || 20}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      display: {
                        ...formData?.display,
                        itemsPerPage: parseInt(e.target.value),
                      },
                    })
                  }
                  className="px-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500 w-full md:w-64"
                >
                  <option value={10}>10</option>
                  <option value={20}>20</option>
                  <option value={50}>50</option>
                  <option value={100}>100</option>
                </select>
              </div>
              <div className="flex items-center gap-2">
                <input
                  type="checkbox"
                  id="compact"
                  checked={formData?.display?.compactMode || false}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      display: {
                        ...formData?.display,
                        compactMode: e.target.checked,
                      },
                    })
                  }
                  className="w-4 h-4 rounded border-slate-300"
                />
                <label htmlFor="compact" className="text-sm text-slate-700">
                  Compact mode
                </label>
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Save Button */}
        <div className="flex gap-2">
          <Button variant="primary" onClick={handleSave} disabled={updateSettings.isPending}>
            {updateSettings.isPending ? 'Saving...' : 'Save Settings'}
          </Button>
          <Button variant="secondary" onClick={() => setFormData(undefined)}>
            Reset
          </Button>
          {updateSettings.isSuccess && <span role="status">Saved</span>}
          {updateSettings.isError && <span role="alert">Could not save your settings.</span>}
        </div>
        <div className="mt-10 border-t pt-6">
          <Button
            variant="danger"
            onClick={async () => {
              const password = prompt('Enter your password to permanently delete this account and all its memories.');
              if (!password || !confirm('Permanently delete all your workspace data?')) return;
              const result = await fetch('/api/v1/auth/account', {
                method: 'DELETE',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ password }),
              });
              if (result.ok) router.push('/');
              else alert('Unable to delete your account. Check your password and retry.');
            }}
          >
            Delete account
          </Button>
        </div>
      </main>
    </div>
  );
}
