import type { ReactNode } from "react";
import { WindowCard } from "@/components/ui";

/**
 * Centered mac-style window for auth screens: frosted glass,
 * soft shadow, traffic-light dots and a gentle enter transition.
 * Original HireFlow styling, not a copy of any other product.
 */
export function AuthShell({
  title,
  subtitle,
  children,
}: {
  title: string;
  subtitle: string;
  children: ReactNode;
}) {
  return (
    <div className="mx-auto flex w-full max-w-md flex-col px-5 py-12 sm:py-16">
      <WindowCard title="HireFlow" className="hf-rise">
        <div className="px-7 pb-8 pt-6 sm:px-9">
          <h1 className="text-[26px] font-semibold leading-tight tracking-tight">
            {title}
          </h1>
          <p className="mt-1.5 text-sm leading-relaxed text-hf-muted">
            {subtitle}
          </p>
          <div className="mt-6">{children}</div>
        </div>
      </WindowCard>
    </div>
  );
}
