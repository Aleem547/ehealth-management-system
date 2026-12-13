// One-click demo accounts for people trying the live site (recruiters, reviewers).
// These logins are already public in the README and only hold fictional data.
// To hide the buttons, set NEXT_PUBLIC_DEMO_LOGINS=off and redeploy.

export type DemoLogin = {
  label: string;
  hint: string;
  email: string;
  password: string;
};

export const demoLoginsEnabled = process.env.NEXT_PUBLIC_DEMO_LOGINS !== "off";

export const demoLogins: DemoLogin[] = [
  {
    label: "Try as a patient",
    hint: "Book with the AI assistant, ask questions",
    email: "neha.kapoor@example.com",
    password: "Patient@12345",
  },
  {
    label: "Try as a doctor",
    hint: "Dr. Sara Thomas · weekly schedule, visit notes",
    email: "doctor@ehealth.demo",
    password: "Doctor@12345",
  },
];
