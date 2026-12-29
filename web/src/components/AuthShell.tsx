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
  visual,
  children,
}: {
  title: string;
  subtitle: string;
  /** Optional left artwork panel; split layout on desktop. */
  visual?: ReactNode;
  children: ReactNode;
}) {
  return (
    <div
      className={`mx-auto flex w-full flex-col px-5 py-12 sm:py-16 ${
        visual ? "max-w-4xl" : "max-w-md"
      }`}
    >
      <WindowCard title="HireFlow" className="hf-rise">
        <div className={visual ? "grid lg:grid-cols-2" : undefined}>
          {visual}
          <div className="px-7 pb-8 pt-6 sm:px-9">
          <h1 className="text-[26px] font-semibold leading-tight tracking-tight">
            {title}
          </h1>
          <p className="mt-1.5 text-sm leading-relaxed text-hf-muted">
            {subtitle}
          </p>
          <div className="mt-6">{children}</div>
          </div>
        </div>
      </WindowCard>
    </div>
  );
}
