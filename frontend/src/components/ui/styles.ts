// Shared class strings for form controls (kept out of .tsx files so fast refresh stays happy).

/** Text-like controls: inset, darker than the surface, 2px outline that reads in sunlight. */
export const controlClass =
  'h-12 w-full rounded-control border-2 border-rule-strong bg-sunken px-3.5 text-lg text-ink ' +
  'placeholder:text-ink-4 transition-colors duration-150 hover:border-ink-3 focus:border-ink ' +
  'aria-invalid:border-alarm disabled:cursor-not-allowed disabled:opacity-50'

/** Map-legend style label for small section headings and eyebrows. */
export const eyebrowClass =
  'font-display text-xs font-bold uppercase tracking-[0.14em] font-stretch-125% text-ink-3'
