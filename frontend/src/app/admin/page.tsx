import { RequireRole } from "@/components/RequireRole";

export default function AdminHome() {
  return (
    <RequireRole role="ADMIN">
      <h1 className="text-2xl font-semibold">Administration</h1>
      <p className="mt-2 text-slate-600">Coming in Step 6.</p>
    </RequireRole>
  );
}