"use client";

import { SettingsDashboard } from "@/components/dashboard/setting-dashboard";
import { AppShell } from "@/components/layout/app-shell";
import { RequireAuth } from "@/components/providers/require-auth";

export default function SettingsPage() {
  return (
    <RequireAuth>
      <AppShell
        title="Settings"
        description="Profile, appearance, and account actions"
      >
        <SettingsDashboard />
      </AppShell>
    </RequireAuth>
  );
}
