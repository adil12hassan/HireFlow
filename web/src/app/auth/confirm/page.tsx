"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useRef, useState } from "react";
import { AuthShell } from "@/components/AuthShell";
import { Button, FormError, Spinner } from "@/components/ui";
import { ApiError, authApi } from "@/lib/api";

function ConfirmInner() {
  const router = useRouter();
  const params = useSearchParams();
  const started = useRef(false);
  const tokenHash = params.get("token_hash");
  const [error, setError] = useState<string | null>(
    tokenHash
      ? null
      : "This verification link is missing its token. Request a new one from the sign in page.",
  );
  const [done, setDone] = useState(false);

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    const type = params.get("type") ?? "signup";
    if (!tokenHash) return;
    // Keep the one-time token out of the address bar and history.
    window.history.replaceState(null, "", "/auth/confirm");
    authApi
      .confirm(tokenHash, type)
      .then(() => {
        setDone(true);
        router.push("/home");
      })
      .catch((err: unknown) => {
        setError(
          err instanceof ApiError
            ? err.message
            : "This verification link is invalid or expired. Request a new one from the sign in page.",
        );
      });
  }, [params, router, tokenHash]);

  return (
    <AuthShell title="Verifying your email" subtitle="One moment while we confirm your account.">
      <FormError message={error} />
      {error ? (
        <p className="mt-4 text-sm text-hf-muted">
          <Link href="/login" className="text-hf-accent hover:underline">
            Back to sign in
          </Link>{" "}
          to resend the verification link.
        </p>
      ) : (
        <p
          className="flex items-center gap-2 text-sm text-hf-muted"
          role="status"
          aria-busy={!done}
        >
          <Spinner label={done ? "Verified" : "Verifying"} />
          {done ? "Verified. Taking you to HireFlow..." : "Verifying..."}
        </p>
      )}
      {done ? (
        <Button className="mt-4 w-full py-3" onClick={() => router.push("/home")}>
          Continue
        </Button>
      ) : null}
    </AuthShell>
  );
}

export default function ConfirmPage() {
  return (
    <Suspense>
      <ConfirmInner />
    </Suspense>
  );
}
