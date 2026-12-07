// The shapes of the JSON the backend sends, matching the Java response records

export type AppointmentStatus = "SCHEDULED" | "COMPLETED" | "CANCELLED";

export interface Appointment {
  id: number;
  patientId: number;
  patientName: string;
  doctorId: number;
  doctorName: string;
  startsAt: string;
  endsAt: string;
  status: AppointmentStatus;
  reason: string | null;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Citation {
  number: number;
  source: string;
  section: string;
  similarity: number;
}

export interface AskResponse {
  answer: string;
  grounded: boolean;
  sources: Citation[];
}

export interface Doctor {
  id: number;
  firstName: string;
  lastName: string;
  specialization: string;
  email: string;
  phone: string | null;
}

// A booking the agent prepared but did NOT make
export interface BookingProposal {
  patientId: number;
  doctorId: number;
  doctorName: string;
  startsAt: string;
  durationMinutes: number;
  date: string;
  time: string;
}

export interface AgentResponse {
  reply: string;
  proposal: BookingProposal | null;
  steps: string[];
}