import Link from "next/link";
import { Card } from "@/components/ui";

const FEATURES = [
  {
    title: "Find work and hire, one account",
    body: "Switch between Find work and Hire modes with the same profile. Ownership is a relationship, not an account type, so you never need a second login to post a job.",
  },
  {
    title: "True applicant status",
    body: "When you apply, you see the real stage of your application - submitted, viewed, shortlisted, interview, offer - instead of silence.",
  },
  {
    title: "Jobs that expire",
    body: "Every job posting carries an expiry date and a last reviewed date. Stale listings close instead of collecting applications forever.",
  },
  {
    title: "A calmer professional network",
    body: "Connections, posts, and messages built around people you actually know, with blocks and reporting enforced in every query.",
  },
];

export default function LandingPage() {
  return (
    <div className="mx-auto max-w-6xl px-5">
      <section className="py-20 text-center sm:py-28">
        <p className="text-sm font-semibold uppercase tracking-widest text-hf-accent">
          HireFlow by ARQYON Tech
        </p>
        <h1 className="mx-auto mt-4 max-w-3xl text-4xl font-semibold tracking-tight sm:text-6xl">
          Find work. Hire people. See the truth.
        </h1>
        <p className="mx-auto mt-5 max-w-2xl text-lg text-hf-muted">
          A professional network and hiring platform where applicants see their
          real status and every job listing is kept honest with an expiry
          date.
        </p>
        <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
          <Link
            href="/signup"
            className="rounded-full bg-hf-accent px-6 py-3 text-base font-medium text-white transition hover:opacity-90"
          >
            Create your account
          </Link>
          <Link
            href="/login"
            className="rounded-full border border-hf-border bg-hf-solid px-6 py-3 text-base font-medium transition hover:opacity-80"
          >
            Sign in
          </Link>
        </div>
        <p className="mt-4 text-sm text-hf-muted">
          HireFlow is in active development. Profiles, jobs, and the network
          arrive phase by phase.
        </p>
      </section>

      <section className="grid gap-5 pb-24 sm:grid-cols-2">
        {FEATURES.map((feature) => (
          <Card key={feature.title} className="p-7">
            <h2 className="text-xl font-semibold tracking-tight">
              {feature.title}
            </h2>
            <p className="mt-2 leading-relaxed text-hf-muted">{feature.body}</p>
          </Card>
        ))}
      </section>
    </div>
  );
}
