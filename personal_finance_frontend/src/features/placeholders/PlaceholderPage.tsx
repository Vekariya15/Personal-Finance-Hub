import { AppShell } from "@/components/layout/AppShell";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";

export function PlaceholderPage({ title, body }: { title: string; body: string }) {
  return (
    <AppShell title={title}>
      <Card>
        <CardTitle>{title}</CardTitle>
        <CardDescription>{body}</CardDescription>
        <p className="mt-4 text-sm text-slate-500">This module is specified in M0 and scheduled after M1.</p>
      </Card>
    </AppShell>
  );
}
