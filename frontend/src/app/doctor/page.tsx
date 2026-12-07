import { RequireRole } from "@/components/RequireRole";

export default function DoctorHome() {
  return (
    <RequireRole role="DOCTOR">
      <h1 className="text-2xl font-semibold">My schedule</h1>
      <p className="mt-2 text-slate-600">Coming in Step 5.</p>
    </RequireRole>
  );
}