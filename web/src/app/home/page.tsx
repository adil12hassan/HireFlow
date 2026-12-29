"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Button, Card, Spinner } from "@/components/ui";
import { ApiError, authApi, profileApi, type ProfileResponse } from "@/lib/api";

type State =
  | { kind: "loading" }
  | { kind: "signed-out" }
  | { kind: "no-profile" }
  | { kind: "profile"; profile: ProfileResponse }
  | { kind: "error"; message: string };

export default function HomePage() {
  const router = useRouter();
  const [state, setState] = useState<State>({ kind: "loading" });
  const [signingOut, setSigningOut] = useState(false);

  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    profileApi
      .me()
      .then((profile) => setState({ kind: "profile", profile }))
      .catch((err: unknown) => {
        if (err instanceof ApiError && err.status === 401) {
          setState({ kind: "signed-out" });
        } else if (err instanceof ApiError && err.status === 404) {
          setState({ kind: "no-profile" });
        } else {
          setState({
            kind: "error",
            message:
              err instanceof ApiError
                ? err.message
                : "Something went wrong loading your account.",
          });
        }
      });
  }, [reloadKey]);

  async function onLogout() {
    if (signingOut) return;
    setSigningOut(true);
    try {
      await authApi.logout();
    } finally {
      router.push("/");
    }
  }

  return (
    <div className="hf-rise mx-auto max-w-3xl px-5 py-14">
      <Card className="p-8">
        {state.kind === "loading" ? (
          <p
            className="flex items-center gap-2 text-hf-muted"
            role="status"
            aria-busy="true"
          >
            <Spinner label="Loading your account" />
            Loading your account...
          </p>
        ) : null}

        {state.kind === "signed-out" ? (
          <>
            <h1 className="text-2xl font-semibold tracking-tight">
              You are not signed in
            </h1>
            <p className="mt-2 text-hf-muted">
              Sign in to see your HireFlow home. Tip: always open the
              site via http://localhost:3000 so your session cookie
              stays on the same host.
            </p>
            <Button
              variant="secondary"
              className="mt-5 mr-3"
              onClick={() => { setState({ kind: "loading" }); setReloadKey((k) => k + 1); }}
            >
              Check again
            </Button>
            <Link
              href="/login"
              className="mt-5 inline-block rounded-full bg-hf-accent-bg px-5 py-2.5 text-sm font-medium text-white transition hover:opacity-90"
            >
              Sign in
            </Link>
          </>
        ) : null}

        {state.kind === "no-profile" ? (
          <>
            <h1 className="text-2xl font-semibold tracking-tight">
              You are signed in
            </h1>
            <p className="mt-2 leading-relaxed text-hf-muted">
              Your account works, but you do not have a HireFlow profile yet.
              Profile creation is the next website phase and is coming soon.
            </p>
          </>
        ) : null}

        {state.kind === "profile" ? (
          <>
            <h1 className="text-2xl font-semibold tracking-tight">
              Welcome, {state.profile.fullName}
            </h1>
            <p className="mt-2 text-hf-muted">
              {state.profile.headline ?? "Your HireFlow home is coming in the next phases."}
            </p>
            <p className="mt-1 text-sm text-hf-muted">
              Profile: /p/{state.profile.slug}
              {state.profile.location ? ` - ${state.profile.location}` : ""}
            </p>
          </>
        ) : null}

        {state.kind === "error" ? (
          <>
            <h1 className="text-2xl font-semibold tracking-tight">
              Could not load your account
            </h1>
            <p className="mt-2 text-hf-muted">{state.message}</p>
            <Button
              variant="secondary"
              className="mt-5"
              onClick={() => { setState({ kind: "loading" }); setReloadKey((k) => k + 1); }}
            >
              Try again
            </Button>
          </>
        ) : null}

        {state.kind === "profile" || state.kind === "no-profile" ? (
          <Button
            variant="secondary"
            className="mt-6"
            loading={signingOut}
            disabled={signingOut}
            onClick={onLogout}
          >
            {signingOut ? "Signing out..." : "Sign out"}
          </Button>
        ) : null}
      </Card>
    </div>
  );
}
