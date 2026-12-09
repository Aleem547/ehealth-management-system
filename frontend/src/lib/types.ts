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
  // Set when this proposal moves an existing visit
  replacesAppointmentId: number | null;
  replacesStartsAt: string | null;
}

export interface AgentResponse {
  reply: string;
  proposal: BookingProposal | null;
  steps: string[];
}

export interface Patient {
  id: number;
  firstName: string;
  lastName: string;
  dateOfBirth: string;
  age: number;
  gender: "MALE" | "FEMALE" | "OTHER";
  bloodGroup: string | null;
  email: string | null;
  phone: string;
  address: {
    addressLine: string | null;
    city: string | null;
    state: string | null;
    postalCode: string | null;
  } | null;
}

// GET /api/departments (DepartmentResponse.java)
export interface Department {
  id: number;
  name: string;
  description: string;
  // Everyday words patients use, e.g. "skin" for Dermatology
  keywords: string[];
  doctorCount: number;
}


// GET /api/patients/{id}/records (MedicalRecordResponse.java): one completed visit
export interface PrescriptionLine {
  medicine: string;
  dose: string;
  frequency: string;
  duration: string;
  instructions: string | null;
}

export interface LabLine {
  testName: string;
  result: string;
  unit: string | null;
  referenceRange: string | null;
  takenOn: string;
}

export interface MedicalRecord {
  appointmentId: number;
  startsAt: string;
  doctorId: number;
  doctorName: string;
  specialization: string;
  reason: string | null;
  // null when the visit was completed without notes
  record: {
    diagnosis: string | null;
    notes: string;
    followUp: string | null;
    writtenAt: string;
    prescriptions: PrescriptionLine[];
    labResults: LabLine[];
  } | null;
}


// GET /api/reminders (ReminderResponse.java)
export interface Reminder {
  id: number;
  appointmentId: number;
  doctorName: string;
  startsAt: string;
  kind: "AUTO" | "MANUAL";
  message: string;
  createdAt: string;
  read: boolean;
}


// POST /api/care (CareResponse.java): one answer from either assistant
export type CareRoute = "BOOKING" | "QUESTION";

export interface CareResponse {
  route: CareRoute;
  reply: string;
  // QUESTION answers: the documents the answer came from
  sources: Citation[];
  grounded: boolean;
  // BOOKING answers: a booking waiting for Confirm, or null
  proposal: BookingProposal | null;
  // "route BOOKING (…)" first, then every tool the agent called
  steps: string[];
}
