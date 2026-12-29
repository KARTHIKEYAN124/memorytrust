'use client';

import { useUserSettings, useUpdateUserSettings } from '@/api/hooks';
import { useAuth } from '@/lib/auth-context';
import { Navbar } from '@/components/layout/navbar';
import { Card, CardBody, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { useState } from 'react';
import { AlertTriangle } from 'lucide-react';

export default function SettingsPage() {
  const { user } = useAuth();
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
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900">
                    {user.email}
                  </p>
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Full Name</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900">
                    {user.name}
                  </p>
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Role</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900 capitalize">
                    {user.role}
                  </p>
                </div>
                <div>
                  <label className="text-sm font-medium text-slate-700">Joined</label>
                  <p className="mt-1 px-4 py-2 bg-slate-100 rounded-lg text-slate-900">
                    {new Date(user.createdAt).toLocaleDateString()}
                  </p>
                </div>
              </div>
              <Button variant="secondary" size="sm">
                Edit Profile
              </Button>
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
                <label className="text-sm font-medium text-slate-700 mb-2 block">Theme</label>
                <select
                  value={formData?.display?.compactMode ? 'dark' : 'light'}
                  className="px-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500 w-full md:w-64"
                >
                  <option value="light">Light</option>
                  <option value="dark">Dark</option>
                  <option value="auto">Auto</option>
                </select>
              </div>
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

        {/* Notification Settings */}
        <Card className="mb-6">
          <CardHeader>
            <CardTitle>Notifications</CardTitle>
            <CardDescription>Manage your notification preferences</CardDescription>
          </CardHeader>
          <CardBody>
            <div className="space-y-4">
              <div className="flex items-center justify-between p-4 bg-slate-50 rounded-lg">
                <div>
                  <p className="font-medium text-slate-900">Email Notifications</p>
                  <p className="text-sm text-slate-600">Receive updates via email</p>
                </div>
                <input
                  type="checkbox"
                  checked={formData?.notifications?.emailNotifications || false}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      notifications: {
                        ...formData?.notifications,
                        emailNotifications: e.target.checked,
                      },
                    })
                  }
                  className="w-4 h-4"
                />
              </div>
              <div className="flex items-center justify-between p-4 bg-slate-50 rounded-lg">
                <div>
                  <p className="font-medium text-slate-900">Conflict Alerts</p>
                  <p className="text-sm text-slate-600">Alert me when conflicts are detected</p>
                </div>
                <input
                  type="checkbox"
                  checked={formData?.notifications?.conflictAlerts || false}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      notifications: {
                        ...formData?.notifications,
                        conflictAlerts: e.target.checked,
                      },
                    })
                  }
                  className="w-4 h-4"
                />
              </div>
              <div className="flex items-center justify-between p-4 bg-slate-50 rounded-lg">
                <div>
                  <p className="font-medium text-slate-900">Security Alerts</p>
                  <p className="text-sm text-slate-600">Alert me about security incidents</p>
                </div>
                <input
                  type="checkbox"
                  checked={formData?.notifications?.securityAlerts || false}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      notifications: {
                        ...formData?.notifications,
                        securityAlerts: e.target.checked,
                      },
                    })
                  }
                  className="w-4 h-4"
                />
              </div>
              <div className="flex items-center justify-between p-4 bg-slate-50 rounded-lg">
                <div>
                  <p className="font-medium text-slate-900">Daily Digest</p>
                  <p className="text-sm text-slate-600">Receive daily summary email</p>
                </div>
                <input
                  type="checkbox"
                  checked={formData?.notifications?.dailyDigest || false}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      notifications: {
                        ...formData?.notifications,
                        dailyDigest: e.target.checked,
                      },
                    })
                  }
                  className="w-4 h-4"
                />
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Privacy Settings */}
        <Card className="mb-6">
          <CardHeader>
            <CardTitle>Privacy & Data</CardTitle>
            <CardDescription>Control how your data is used</CardDescription>
          </CardHeader>
          <CardBody>
            <div className="space-y-4">
              <div>
                <label className="text-sm font-medium text-slate-700 mb-2 block">Data Retention</label>
                <select
                  value={formData?.privacy?.dataRetention || 'year'}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      privacy: {
                        ...formData?.privacy,
                        dataRetention: e.target.value as any,
                      },
                    })
                  }
                  className="px-4 py-2 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500 w-full md:w-64"
                >
                  <option value="month">1 Month</option>
                  <option value="quarter">3 Months</option>
                  <option value="year">1 Year</option>
                  <option value="never">Never Delete</option>
                </select>
              </div>
              <div className="flex items-center justify-between p-4 bg-slate-50 rounded-lg">
                <div>
                  <p className="font-medium text-slate-900">Share Analytics</p>
                  <p className="text-sm text-slate-600">Help improve MemoryTrust with usage data</p>
                </div>
                <input
                  type="checkbox"
                  checked={formData?.privacy?.shareAnalytics || false}
                  onChange={(e) =>
                    setFormData({
                      ...formData,
                      privacy: {
                        ...formData?.privacy,
                        shareAnalytics: e.target.checked,
                      },
                    })
                  }
                  className="w-4 h-4"
                />
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Save Button */}
        <div className="flex gap-2">
          <Button variant="primary" onClick={handleSave} disabled={updateSettings.isPending}>
            {updateSettings.isPending ? 'Saving...' : 'Save Settings'}
          </Button>
          <Button variant="secondary">Reset</Button>
        </div>
      </main>
    </div>
  );
}
