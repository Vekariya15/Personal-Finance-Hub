import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { useLogout, useMe } from "@/features/auth/useAuth";
import { ApiError } from "@/lib/api";

export function Topbar({ title }: { title: string }) {
  const me = useMe();
  const logout = useLogout();

  const isUnauthenticated =
    me.error instanceof ApiError && me.error.status === 401;

  return (
    <header className="flex h-14 items-center justify-between border-b border-slate-200 bg-white px-6">
      <h1 className="text-base font-semibold text-slate-900">{title}</h1>
      <div className="flex items-center gap-3">
        {me.data ? (
          <>
            <span className="text-sm text-slate-600">{me.data.displayName}</span>
            <Button
              variant="outline"
              size="sm"
              onClick={() => logout.mutate()}
              disabled={logout.isPending}
            >
              Sign out
            </Button>
          </>
        ) : (
          <>
            <span className="text-sm text-slate-500">
              {isUnauthenticated ? "Not signed in" : "Session"}
            </span>
            <Button variant="outline" size="sm" asChild>
              <Link to="/login">Sign in</Link>
            </Button>
          </>
        )}
      </div>
    </header>
  );
}
