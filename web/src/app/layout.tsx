import type { Metadata } from "next";
import type { ReactNode } from "react";
import { Footer, Nav } from "@/components/Nav";
import "./globals.css";

export const metadata: Metadata = {
  title: "HireFlow - Find work. Hire people. See the truth.",
  description:
    "HireFlow is a professional network and hiring platform by ARQYON Tech with true applicant status and jobs that expire unless reviewed.",
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="en" className="h-full">
      <body className="flex min-h-full flex-col">
        <Nav />
        <main className="flex-1">{children}</main>
        <Footer />
      </body>
    </html>
  );
}
