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

  return (
    <AuthShell
      title="Check your email"
      subtitle={
        context === "reset"
          ? "We have sent a password reset link."
          : "We have sent a verification link."
      }
    >
      <div className="flex flex-col gap-4">
        <FormError message={error} />
        <FormNotice message={notice} />
        <p className="text-sm leading-relaxed text-hf-muted">
          Email sent{email ? (
            <>
              {" "}
              to <span className="text-hf-text">{email}</span>
            </>
          ) : null}
          . Open your mailbox and click the link in the email.{" "}
          {context === "reset"
            ? "You will set a new password and then be signed in automatically."
            : "You will be signed in automatically and taken to HireFlow."}
        </p>
        <p className="text-sm leading-relaxed text-hf-muted">
          It can take a few minutes. If you do not see it, check the spam
          or junk folder before resending.
        </p>
        <Button
          type="button"
          loading={busy}
          disabled={busy}
          onClick={onResend}
          className="mt-1 w-full py-3"
        >
          {busy ? "Sending..." : "Resend email"}
        </Button>
        <p className="text-center text-sm text-hf-muted">
          <Link href="/login" className="text-hf-accent hover:underline">
            Back to sign in
          </Link>
        </p>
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
