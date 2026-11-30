import { Link } from "react-router-dom";
import { AppShell } from "@/components/layout/AppShell";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { useMe } from "@/features/auth/useAuth";
import { ApiError } from "@/lib/api";

export function DashboardPage() {
  const me = useMe();

  if (me.isLoading) {
    return (
      <AppShell title="Dashboard">
        <div className="grid gap-4 md:grid-cols-4" aria-label="Loading dashboard">
          <Skeleton className="h-28" />
          <Skeleton className="h-28" />
          <Skeleton className="h-28" />
          <Skeleton className="h-28" />
        </div>
      </AppShell>
    );
  }

  if (me.isError) {
    const isUnauthorized = me.error instanceof ApiError && me.error.status === 401;
    if (isUnauthorized) {
      return (
        <AppShell title="Dashboard">
          <Card>
            <CardTitle>Sign in required</CardTitle>
            <CardDescription>
              Sign in or create an owner account to set up brokers, accounts, and investment transactions.
            </CardDescription>
            <div className="mt-4 flex gap-3">
              <Button asChild>
                <Link to="/login">Sign in</Link>
              </Button>
              <Button variant="outline" asChild>
                <Link to="/register">Register</Link>
              </Button>
            </div>
          </Card>
        </AppShell>
      );
    }

    return (
      <AppShell title="Dashboard">
        <Card>
          <CardTitle>Unable to load session</CardTitle>
          <CardDescription>
            {me.error instanceof Error ? me.error.message : "Backend request failed."}
          </CardDescription>
          <div className="mt-4">
            <Button variant="outline" onClick={() => me.refetch()}>
              Retry
            </Button>
          </div>
        </Card>
      </AppShell>
    );
  }

  return (
    <AppShell title="Dashboard">
      <Card>
        <CardTitle>No accounts yet</CardTitle>
        <CardDescription>
          Your investment ledger is empty. Add a broker or investment account and record your first
          deposit or opening position to compute holdings, cash balances, and XIRR.
        </CardDescription>
        <div className="mt-4 flex gap-3">
          <Button asChild>
            <Link to="/brokers">Set up brokers &amp; accounts</Link>
          </Button>
          <Button variant="outline" asChild>
            <Link to="/transactions">View transactions</Link>
          </Button>
        </div>
      </Card>
    </AppShell>
  );
}
