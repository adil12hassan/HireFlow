"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useRef, useState, type FormEvent } from "react";
import { AuthShell } from "@/components/AuthShell";
import { Button, Field, FormError, FormNotice, Spinner } from "@/components/ui";
import {
  ApiError,
  authApi,
  emailFailureMessage,
  isSuccess,
  profileApi,
} from "@/lib/api";

function ConfirmInner() {
  const router = useRouter();
  const params = useSearchParams();
  const started = useRef(false);
  const tokenHash = params.get("token_hash");
  const [error, setError] = useState<string | null>(
    tokenHash
      ? null
      : "This verification link is missing its token. Request a new link below.",
  );
  const [done, setDone] = useState(false);
  const [email, setEmail] = useState("");
  const [resendBusy, setResendBusy] = useState(false);
  const [resendError, setResendError] = useState<string | null>(null);
  const [resendNotice, setResendNotice] = useState<string | null>(null);

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    const type = params.get("type") ?? "signup";
    if (!tokenHash) return;
    // Keep the one-time token out of the address bar and history.
    window.history.replaceState(null, "", "/auth/confirm");
    authApi
      .confirm(tokenHash, type)
      .then(async () => {
        // Verified is not enough: prove the session cookie works
        // before redirecting, or /home bounces to "not signed in".
        // 404 from /me means signed in without a profile yet.
        for (let attempt = 0; attempt < 2; attempt++) {
          try {
            await profileApi.me();
            setDone(true);
            router.push("/home");
            return;
          } catch (err) {
            if (err instanceof ApiError && err.status === 404) {
              setDone(true);
              router.push("/home");
              return;
            }
            if (attempt === 0) {
              await new Promise((r) => setTimeout(r, 600));
            }
          }
        }
        setError(
          "Your email is verified, but we could not start your session in this browser. Please sign in with your email and password.",
        );
      })
      .catch((err: unknown) => {
        setError(
          err instanceof ApiError
            ? err.message
            : "This verification link is invalid or expired. Request a new link below.",
        );
      });
  }, [params, router, tokenHash]);

  async function onResend(event: FormEvent) {
    event.preventDefault();
    if (resendBusy) return;
    setResendBusy(true);
    setResendError(null);
    setResendNotice(null);
    try {
      const result = await authApi.resend(email);
      if (isSuccess(result)) {
        setResendNotice(
          "A new verification email has been sent. Check your mailbox, including the spam folder, and click the new link. Old links will not work.",
        );
      } else {
        setResendError(
          "Your email could not be delivered. Kindly try again.",
        );
      }
    } catch (err) {
      setResendError(emailFailureMessage(err));
    } finally {
      setResendBusy(false);
    }
  }

  return (
    <AuthShell
      title={done ? "You are verified" : "Verifying your email"}
      subtitle={
        done
          ? "Taking you to HireFlow."
          : "One moment while we confirm your account."
      }
    >
      {error ? (
        <div className="flex flex-col gap-4">
          <FormError message={error} />
          <p className="text-sm leading-relaxed text-hf-muted">
            Links are single-use and expire, so an old or already-clicked
            link will not work again. Enter your email and we will send a
            fresh verification link.
          </p>
          <form
            onSubmit={onResend}
            aria-busy={resendBusy}
            className="flex flex-col gap-4"
          >
            <FormError message={resendError} />
            <FormNotice message={resendNotice} />
            <Field
              label="Email"
              type="email"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              disabled={resendBusy}
              placeholder="you@example.com"
            />
            <Button
              type="submit"
              loading={resendBusy}
              disabled={resendBusy}
              className="w-full py-3"
            >
              {resendBusy ? "Sending..." : "Send a new verification link"}
            </Button>
          </form>
          <p className="text-center text-sm text-hf-muted">
            Already verified?{" "}
            <Link href="/login" className="text-hf-accent hover:underline">
              Sign in
            </Link>
          </p>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-4 py-4 text-center">
          <span
            aria-hidden="true"
            className="hf-pop flex h-16 w-16 items-center justify-center rounded-[22px] bg-gradient-to-br from-[#30d158] to-[#0a84ff] shadow-[0_14px_30px_rgba(48,209,88,0.4)]"
          >
            {done ? (
              <svg
                viewBox="0 0 24 24"
                className="h-8 w-8 text-white"
                fill="none"
                stroke="currentColor"
                strokeWidth="2.4"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <path d="m5 13 4 4L19 7" />
              </svg>
            ) : (
              <Spinner label="Verifying" />
            )}
          </span>
          <p
            className="flex items-center gap-2 text-sm text-hf-muted"
            role="status"
            aria-busy={!done}
          >
            {done
              ? "Verified. Taking you to HireFlow..."
              : "Verifying your link..."}
          </p>
          {done ? (
            <Button className="w-full py-3" onClick={() => router.push("/home")}>
              Continue
            </Button>
          ) : null}
        </div>
      )}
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
