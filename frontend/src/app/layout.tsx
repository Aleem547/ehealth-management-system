import type { Metadata } from "next";
import { Inter_Tight, JetBrains_Mono } from "next/font/google";
import { AppFrame } from "@/components/AppFrame";
import { ServerWake } from "@/components/ServerWake";
import { AuthProvider } from "@/lib/auth";
import "./globals.css";

// Next.js downloads the fonts at build time and serves them itself:
// no request to Google from the visitor's browser
const sans = Inter_Tight({
  subsets: ["latin"],
  weight: ["300", "400", "500", "600"],
  variable: "--font-inter-tight",
});
const mono = JetBrains_Mono({
  subsets: ["latin"],
  weight: ["500"],
  variable: "--font-jetbrains-mono",
});

export const metadata: Metadata = {
  title: "Defence General Hospital",
  description: "Hospital appointments with an AI booking assistant (portfolio project, fictional data)",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={`${sans.variable} ${mono.variable}`}>
      <body className="min-h-screen font-sans text-ink antialiased">
        <ServerWake />
        <AuthProvider>
          <AppFrame>{children}</AppFrame>
        </AuthProvider>
      </body>
    </html>
  );
}