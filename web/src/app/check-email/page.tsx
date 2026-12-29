"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { AuthShell } from "@/components/AuthShell";
import { Button, FormError, FormNotice } from "@/components/ui";
import { authApi, emailFailureMessage, isSuccess } from "@/lib/api";

/**
 * Shown only after the server answered success=true, which means
 * the auth provider accepted the email for sending. Inbox
 * delivery is not claimed as proven: the resend button and the
 * spam-folder hint cover the case where it does not arrive.
 */
function CheckEmailInner() {
  const params = useSearchParams();
  const context = params.get("context") === "reset" ? "reset" : "signup";
  const email = params.get("email") ?? "";
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  async function onResend() {
    if (busy) return;
    if (!email) {
      setError("We do not have your email on this screen. Go back and try again.");
      return;
    }
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      const result =
        context === "reset"
          ? await authApi.forgot(email)
          : await authApi.resend(email);
      if (isSuccess(result)) {
        setNotice(
          "Email sent again. Check your mailbox, including the spam folder.",
        );
      } else {
        setError("Your email could not be delivered. Kindly try again.");
      }
    } catch (err) {
      setError(emailFailureMessage(err));
    } finally {
      setBusy(false);
    }
  }

  const steps =
    context === "reset"
      ? [
          "Open your mailbox and find the HireFlow email.",
          "Click the reset link in that email.",
          "Set a new password and you will be signed in automatically.",
        ]
      : [
          "Open your mailbox and find the HireFlow email.",
          "Click the verification link in that email.",
          "You will be signed in automatically - no need to log in again.",
        ];

  return (
    <AuthShell
      title="Check your email"
      subtitle={
        context === "reset"
          ? "A password reset link is on its way."
          : "A verification link is on its way."
      }
    >
      <div className="flex flex-col gap-5">
        <div
          aria-hidden="true"
          className="hf-pop mx-auto flex h-16 w-16 items-center justify-center rounded-[22px] bg-gradient-to-br from-[#0a84ff] to-[#bf5af2] shadow-[0_14px_30px_rgba(10,132,255,0.4)]"
        >
          <svg
            viewBox="0 0 24 24"
            className="h-8 w-8 text-white"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.8"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <rect x="3" y="5" width="18" height="14" rx="3" />
            <path d="m4 7 8 6 8-6" />
          </svg>
        </div>

        <p className="text-center text-[15px] leading-relaxed text-hf-muted">
          Email has been sent
          {email ? (
            <>
              {" "}
              to{" "}
              <span className="font-medium text-hf-text">{email}</span>
            </>
          ) : (
            " to your mailbox"
          )}
          . Kindly check your mailbox and verify.
        </p>

        <ol className="flex flex-col gap-3">
          {steps.map((step, index) => (
            <li key={step} className="flex items-start gap-3 text-sm">
              <span
                aria-hidden="true"
                className="mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-hf-accent-bg text-xs font-semibold text-white"
              >
                {index + 1}
              </span>
              <span className="leading-relaxed text-hf-muted">{step}</span>
            </li>
          ))}
        </ol>

        <p className="rounded-2xl border border-hf-border bg-hf-solid/70 px-4 py-3 text-[13px] leading-relaxed text-hf-muted">
          The link opens in a new tab and signs you in there. After that,
          you can safely close this old tab. It can take a few minutes -
          check the spam or junk folder before resending.
        </p>

        <FormError message={error} />
        <FormNotice message={notice} />

        <Button
          type="button"
          loading={busy}
          disabled={busy}
          onClick={onResend}
          className="w-full py-3"
        >
          {busy ? "Sending..." : "Resend email"}
        </Button>
        <Link
          href="/login"
          className="inline-flex w-full items-center justify-center rounded-full border border-hf-border bg-hf-solid/80 px-5 py-3 text-sm font-medium transition duration-200 hover:-translate-y-px hover:bg-hf-solid active:scale-[0.98]"
        >
          I have verified, sign in
        </Link>
      </div>
    </AuthShell>
  );
}

export default function CheckEmailPage() {
  return (
    <Suspense>
      <CheckEmailInner />
    </Suspense>
  );
}
