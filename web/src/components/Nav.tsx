import Link from "next/link";

export function Nav() {
  return (
    <header className="hf-glass sticky top-0 z-40 border-b border-hf-border">
      <nav className="mx-auto flex h-14 max-w-6xl items-center justify-between px-5">
        <Link
          href="/"
          className="flex items-center gap-2.5 text-lg font-semibold tracking-tight transition hover:opacity-80"
        >
          <span
            aria-hidden="true"
            className="flex h-8 w-8 items-center justify-center rounded-[10px] bg-gradient-to-br from-[#0a84ff] to-[#bf5af2] text-[15px] font-bold text-white shadow-[0_6px_16px_rgba(10,132,255,0.4)]"
          >
            H
          </span>
          HireFlow
        </Link>
        <div className="flex items-center gap-2 text-sm">
          <Link
            href="/login"
            className="rounded-full px-4 py-2 font-medium text-hf-text transition duration-200 hover:bg-hf-solid active:scale-[0.98]"
          >
            Sign in
          </Link>
          <Link
            href="/signup"
            className="rounded-full bg-hf-accent-bg px-4 py-2 font-medium text-white shadow-[0_6px_16px_rgba(10,100,216,0.35)] transition duration-200 hover:-translate-y-px hover:brightness-110 active:scale-[0.98]"
          >
            Join now
          </Link>
        </div>
      </nav>
    </header>
  );
}

export function Footer() {
  return (
    <footer className="border-t border-hf-border py-8">
      <div className="mx-auto flex max-w-6xl flex-col gap-2 px-5 text-sm text-hf-muted sm:flex-row sm:items-center sm:justify-between">
        <p>HireFlow by ARQYON Tech</p>
        <p>Engineering intelligent, secure, and scalable digital solutions.</p>
      </div>
    </footer>
  );
}
