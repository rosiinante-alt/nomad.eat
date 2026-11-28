/** Brand wordmark: lowercase "nomad.eat" with a gold plate-dot period. */
export function Wordmark({ className = "" }: { className?: string }) {
  return (
    <span aria-label="nomad dot eat" role="img" className={`font-display italic leading-none text-(--brand-pine) dark:text-foreground ${className}`}>
      <span aria-hidden>nomad</span>
      <span aria-hidden className="mx-[0.06em] inline-block h-[0.2em] w-[0.2em] rounded-full bg-(--brand-gold) align-baseline shadow-[inset_0_-1px_0_rgb(0_0_0/0.15)]" />
      <span aria-hidden>eat</span>
    </span>
  );
}
