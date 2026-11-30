import { NavLink } from "react-router-dom";
import { NAV_ITEMS } from "./nav";
import { cn } from "@/lib/cn";

export function Sidebar() {
  return (
    <aside className="flex w-60 shrink-0 flex-col bg-slate-900 text-slate-100">
      <div className="border-b border-slate-700 px-4 py-5">
        <p className="text-sm font-semibold tracking-wide">Personal Finance Hub</p>
        <p className="mt-1 text-xs text-slate-400">Investment ledger</p>
      </div>
      <nav className="flex flex-1 flex-col gap-0.5 p-3" aria-label="Primary">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.to === "/"}
            className={({ isActive }) =>
              cn(
                "rounded-md px-3 py-2 text-sm text-slate-300 hover:bg-slate-800 hover:text-white",
                isActive && "bg-slate-800 text-white",
              )
            }
          >
            {item.label}
          </NavLink>
        ))}
      </nav>
    </aside>
  );
}
