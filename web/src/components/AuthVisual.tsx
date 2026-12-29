/**
 * Original decorative panel for the login split layout: gradient
 * artwork with an abstract mac-style HireFlow window mock.
 * No external image, no copied design, no invented stats.
 */
export function AuthVisual() {
  return (
    <div
      aria-hidden="true"
      className="relative hidden overflow-hidden bg-gradient-to-br from-[#0a84ff] via-[#5e5ce6] to-[#bf5af2] lg:block"
    >
      <div className="absolute -left-16 -top-16 h-64 w-64 rounded-full bg-white/20 blur-3xl" />
      <div className="absolute -bottom-20 -right-10 h-72 w-72 rounded-full bg-[#30d158]/30 blur-3xl" />
      <div className="relative flex h-full flex-col justify-between p-9 text-white">
        <div>
          <p className="text-[28px] font-semibold leading-tight tracking-tight">
            Find work.
            <br />
            Hire talent.
          </p>
          <p className="mt-3 max-w-xs text-sm leading-relaxed text-white/85">
            One account for both sides of hiring, with honest application
            status at every step.
          </p>
        </div>

        <div className="hf-rise rounded-[24px] border border-white/30 bg-white/15 p-5 shadow-[0_24px_50px_rgba(0,0,0,0.25)] backdrop-blur-xl">
          <div className="flex items-center gap-2">
            <span className="h-3 w-3 rounded-full bg-[#ff5f57]" />
            <span className="h-3 w-3 rounded-full bg-[#febc2e]" />
            <span className="h-3 w-3 rounded-full bg-[#28c840]" />
            <span className="ml-2 text-xs font-medium text-white/80">
              HireFlow
            </span>
          </div>
          <div className="mt-5 flex items-center gap-3">
            <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-[#ffd60a] to-[#ff9f0a] text-lg font-bold text-white shadow-lg">
              H
            </span>
            <span className="flex-1">
              <span className="block h-3 w-32 rounded-full bg-white/80" />
              <span className="mt-2 block h-2.5 w-44 rounded-full bg-white/45" />
            </span>
            <span className="rounded-full bg-[#30d158] px-3 py-1 text-[11px] font-semibold text-white">
              Open to work
            </span>
          </div>
          <div className="mt-5 space-y-2.5">
            <span className="block h-2.5 w-full rounded-full bg-white/35" />
            <span className="block h-2.5 w-4/5 rounded-full bg-white/25" />
            <span className="block h-2.5 w-3/5 rounded-full bg-white/20" />
          </div>
          <div className="mt-5 flex gap-2">
            <span className="rounded-full bg-white/20 px-3 py-1 text-[11px] font-medium">
              True applicant status
            </span>
            <span className="rounded-full bg-white/20 px-3 py-1 text-[11px] font-medium">
              Expiring jobs
            </span>
          </div>
        </div>

        <p className="text-xs text-white/70">
          Engineering intelligent, secure, and scalable digital solutions.
        </p>
      </div>
    </div>
  );
}
