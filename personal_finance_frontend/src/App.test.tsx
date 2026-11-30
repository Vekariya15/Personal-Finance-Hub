import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AppRoutes } from "./App";
import * as apiModule from "./lib/api";

function renderApp(initialPath = "/") {
  const client = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
    },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[initialPath]}>
        <AppRoutes />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("App shell and dashboard states", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders primary navigation and sign-in state when unauthenticated", async () => {
    vi.spyOn(apiModule, "fetchMe").mockRejectedValue(
      new apiModule.ApiError("Authentication is required", 401, "UNAUTHENTICATED", "Unauthenticated"),
    );

    renderApp("/");

    expect(screen.getByRole("link", { name: "Dashboard" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Brokers & Accounts" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Transactions" })).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText("Sign in required")).toBeInTheDocument();
    });
    expect(screen.queryByText(/₹0\.00/)).not.toBeInTheDocument();
  });

  it("renders empty accounts state without fake NAV when signed in", async () => {
    vi.spyOn(apiModule, "fetchMe").mockResolvedValue({
      id: "user-1",
      email: "owner@example.com",
      displayName: "Owner",
    });

    renderApp("/");

    await waitFor(() => {
      expect(screen.getByText("No accounts yet")).toBeInTheDocument();
    });
    expect(screen.getByText("Owner")).toBeInTheDocument();
    expect(screen.queryByText(/₹0\.00/)).not.toBeInTheDocument();
  });
});
