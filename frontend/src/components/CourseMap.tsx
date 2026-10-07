import { cn } from '@/lib/utils'
import { PLAYER_COLORS } from '@/lib/playerColor'

// How the game works, drawn as an orienteering course on a topo map: start triangle, numbered
// controls joined by the purple overprint, and a few player dots. The steps are real content,
// so they are also an ordered list below the (decorative) drawing.

type Point = [number, number]

// Smooth closed contour around (cx, cy): a wobbly circle traced with Catmull-Rom curves.
function contour(cx: number, cy: number, radius: number, seed: number): string {
  const points: Point[] = []
  const steps = 28
  for (let i = 0; i < steps; i++) {
    const t = (i / steps) * Math.PI * 2
    const wobble =
      1 + 0.14 * Math.sin(2 * t + seed) + 0.08 * Math.sin(3 * t + seed * 1.7) + 0.04 * Math.sin(5 * t + seed * 2.3)
    points.push([cx + Math.cos(t) * radius * wobble * 1.25, cy + Math.sin(t) * radius * wobble * 0.85])
  }
  const at = (i: number) => points[(i + steps) % steps]
  let d = `M${at(0)[0].toFixed(1)} ${at(0)[1].toFixed(1)}`
  for (let i = 0; i < steps; i++) {
    const [p0, p1, p2, p3] = [at(i - 1), at(i), at(i + 1), at(i + 2)]
    const c1: Point = [p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6]
    const c2: Point = [p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6]
    d += ` C${c1[0].toFixed(1)} ${c1[1].toFixed(1)} ${c2[0].toFixed(1)} ${c2[1].toFixed(1)} ${p2[0].toFixed(1)} ${p2[1].toFixed(1)}`
  }
  return `${d} Z`
}

// two hills; every fifth line would be an index contour on a real map, here the outermost is
const HILLS = [
  { cx: 292, cy: 78, levels: 6, step: 15, seed: 0.6 },
  { cx: 70, cy: 196, levels: 4, step: 17, seed: 2.1 },
]
const CONTOURS = HILLS.flatMap((hill) =>
  Array.from({ length: hill.levels }, (_, level) => ({
    d: contour(hill.cx, hill.cy, 10 + level * hill.step, hill.seed + level * 0.35),
    index: level === hill.levels - 1,
  })),
)

const START: Point = [54, 74]
const CONTROLS: Point[] = [
  [152, 136],
  [252, 58],
  [334, 170],
]
const CONTROL_R = 15

// trim a leg so it stops at the circle (or triangle) edges, as course lines do
function leg(from: Point, to: Point, trimFrom: number, trimTo: number) {
  const [dx, dy] = [to[0] - from[0], to[1] - from[1]]
  const length = Math.hypot(dx, dy)
  const [ux, uy] = [dx / length, dy / length]
  return {
    x1: from[0] + ux * trimFrom,
    y1: from[1] + uy * trimFrom,
    x2: to[0] - ux * trimTo,
    y2: to[1] - uy * trimTo,
  }
}

const STEPS = [
  { title: 'Create a room', text: 'Pick a username and open a lobby.' },
  { title: 'Share the code', text: 'Friends join with 6 digits or your link.' },
  { title: 'See everyone live', text: 'Every player’s position on one map.' },
]

export function CourseMap({ className }: { className?: string }) {
  const legs = [leg(START, CONTROLS[0], 15, CONTROL_R + 4), leg(CONTROLS[0], CONTROLS[1], CONTROL_R + 4, CONTROL_R + 4), leg(CONTROLS[1], CONTROLS[2], CONTROL_R + 4, CONTROL_R + 4)]
  const labelOffsets: Point[] = [
    [-30, 26],
    [22, -14],
    [24, -18],
  ]

  return (
    <figure className={cn('flex flex-col overflow-hidden rounded-card bg-surface shadow-lift', className)}>
      <svg viewBox="0 0 400 240" className="block h-auto w-full" aria-hidden="true" focusable="false">
        <g fill="none" stroke="var(--color-contour)" strokeLinejoin="round">
          {CONTOURS.map((c, i) => (
            <path key={i} d={c.d} strokeWidth={c.index ? 2.25 : 1.25} />
          ))}
        </g>

        {/* other players, already out on the course */}
        <circle cx={226} cy={100} r={8} fill={PLAYER_COLORS[1]} stroke="#fff" strokeWidth={2.5} />
        <circle cx={278} cy={148} r={8} fill={PLAYER_COLORS[2]} stroke="#fff" strokeWidth={2.5} />

        <g fill="none" stroke="var(--color-course)" strokeWidth={2.5} strokeLinecap="round">
          <path d={`M${START[0]} ${START[1] - 15} L${START[0] + 13} ${START[1] + 8} L${START[0] - 13} ${START[1] + 8} Z`} strokeLinejoin="round" />
          {legs.map((l, i) => (
            <line key={i} {...l} />
          ))}
          {CONTROLS.map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r={CONTROL_R} />
          ))}
        </g>
        <g fill="var(--color-course)" fontFamily="var(--font-display)" fontWeight={800} fontSize={20}>
          {CONTROLS.map(([x, y], i) => (
            <text key={i} x={x + labelOffsets[i][0]} y={y + labelOffsets[i][1]} textAnchor="middle">
              {i + 1}
            </text>
          ))}
        </g>

        {/* you, at the last control */}
        <circle cx={CONTROLS[2][0]} cy={CONTROLS[2][1]} r={8} fill="var(--color-beacon)" className="origin-center animate-beacon [transform-box:fill-box]" />
        <circle cx={CONTROLS[2][0]} cy={CONTROLS[2][1]} r={8} fill="var(--color-beacon)" stroke="#fff" strokeWidth={2.5} />
      </svg>

      <ol className="grid grid-cols-3 gap-3 border-t border-rule px-4 py-4 sm:gap-5 sm:px-6 sm:py-5">
        {STEPS.map((step, i) => (
          <li key={step.title} className="flex flex-col gap-1">
            <span
              aria-hidden="true"
              className="flex size-7 items-center justify-center rounded-full border-2 border-course font-display text-sm font-extrabold text-course"
            >
              {i + 1}
            </span>
            <span className="text-sm leading-snug font-bold text-ink sm:text-base">{step.title}</span>
            <span className="hidden text-sm text-ink-3 sm:block">{step.text}</span>
          </li>
        ))}
      </ol>
    </figure>
  )
}
