import { QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { LoginPage } from "@/features/auth/LoginPage";
import { RegisterPage } from "@/features/auth/RegisterPage";
import { DashboardPage } from "@/features/dashboard/DashboardPage";
import { PlaceholderPage } from "@/features/placeholders/PlaceholderPage";
import { queryClient } from "@/lib/queryClient";

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<DashboardPage />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route
        path="/portfolio"
        element={<PlaceholderPage title="Portfolio" body="Consolidated portfolio valuation and allocations." />}
      />
      <Route
        path="/holdings"
        element={<PlaceholderPage title="Holdings" body="Open FIFO lots, average cost, and unrealized P&L." />}
      />
      <Route
        path="/transactions"
        element={<PlaceholderPage title="Transactions" body="Investment ledger with atomic cash postings." />}
      />
      <Route
        path="/brokers"
        element={<PlaceholderPage title="Brokers & Accounts" body="Configurable platforms and investment accounts." />}
      />
      <Route
        path="/assets"
        element={<PlaceholderPage title="Assets" body="Stocks, ETFs, mutual funds, crypto tokens, and manual prices." />}
      />
      <Route
        path="/analytics"
        element={<PlaceholderPage title="Analytics" body="XIRR performance, realized/unrealized P&L, and concentration." />}
      />
      <Route
        path="/cash"
        element={<PlaceholderPage title="Cash" body="Account-level investment cash balances and ledger entries." />}
      />
      <Route
        path="/crypto"
        element={<PlaceholderPage title="Crypto" body="Crypto exchange and wallet holdings and staking rewards." />}
      />
      <Route
        path="/reports"
        element={<PlaceholderPage title="Reports" body="Monthly cash flows, realized P&L, and exportable statements." />}
      />
      <Route
        path="/personal-finance"
        element={
          <PlaceholderPage
            title="Personal Finance"
            body="Coming soon: separate personal banking, income, expenses, budgets, and net worth."
          />
        }
      />
      <Route
        path="/settings"
        element={<PlaceholderPage title="Settings" body="Reporting currency, display timezone, and fee preferences." />}
      />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

export default App;
