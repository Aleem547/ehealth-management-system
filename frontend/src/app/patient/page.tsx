import { RequireRole } from "@/components/RequireRole";

export default function PatientHome() {
  return (
    <RequireRole role="PATIENT">
      <h1 className="text-2xl font-semibold">My appointments</h1>
      <p className="mt-2 text-slate-600">Coming in Step 3.</p>
    </RequireRole>
  );
}