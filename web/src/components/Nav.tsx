import Link from "next/link";

export function Nav() {
  return (
    <header className="hf-glass sticky top-0 z-40 border-b border-hf-border">
      <nav className="mx-auto flex h-14 max-w-6xl items-center justify-between px-5">
        <Link href="/" className="text-lg font-semibold tracking-tight">
          HireFlow
        </Link>
        <div className="flex items-center gap-2 text-sm">
          <Link
            href="/login"
            className="rounded-full px-4 py-2 font-medium text-hf-text transition hover:bg-hf-solid"
          >
            Sign in
          </Link>
          <Link
            href="/signup"
            className="rounded-full bg-hf-accent px-4 py-2 font-medium text-white transition hover:opacity-90"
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
