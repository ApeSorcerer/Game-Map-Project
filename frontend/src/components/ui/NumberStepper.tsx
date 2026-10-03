import type { InputHTMLAttributes, ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { FieldError } from './Field'
import { MinusIcon, PlusIcon } from './icons'
import { useFieldIds } from './useFieldIds'

export interface NumberStepperProps
  extends Omit<InputHTMLAttributes<HTMLInputElement>, 'type' | 'value' | 'onChange' | 'min' | 'max' | 'size'> {
  label: string
  /** Kept as text so the field can be cleared while typing. */
  value: string
  onChange: (value: string) => void
  min: number
  max: number
  step?: number
  hint?: ReactNode
  error?: ReactNode
  className?: string
}

const stepButton =
  'absolute bottom-0.5 inline-flex size-11 items-center justify-center bg-surface text-ink transition-[background-color,transform] duration-150 ease-snap ' +
  'enabled:hover:bg-sunken enabled:active:scale-[0.94] focus-visible:-outline-offset-4 disabled:text-ink-4 [&_svg]:size-5'

/**
 * A native number input (so min / max / step / required validate on submit) with large − / +
 * buttons laid over its ends. The <label> holds only the text and the input; the buttons sit
 * outside it, because a label may contain just the one control it labels.
 */
export function NumberStepper({
  label,
  value,
  onChange,
  min,
  max,
  step = 1,
  hint,
  error,
  disabled,
  id: idProp,
  className,
  ...inputProps
}: NumberStepperProps) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  const current = Number.parseInt(value, 10)
  const clamp = (n: number) => Math.min(max, Math.max(min, n))
  const stepBy = (delta: number) => onChange(String(clamp(Number.isFinite(current) ? current + delta : min)))

  return (
    <div className={cn('flex flex-col gap-1.5', className)}>
      <div className={cn('relative w-fit', disabled && 'opacity-50')}>
        <label htmlFor={id} className="flex flex-col gap-1.5">
          <span className="text-base font-bold text-ink-2">{label}</span>
          <input
            id={id}
            type="number"
            inputMode="numeric"
            min={min}
            max={max}
            step={step}
            disabled={disabled}
            value={value}
            aria-invalid={invalid || undefined}
            aria-describedby={describedBy}
            onChange={(event) => onChange(event.target.value)}
            className={cn(
              'h-12 w-46 rounded-control border-2 border-rule-strong bg-sunken px-12 text-center font-mono text-xl font-bold text-ink tabular-nums',
              'transition-colors duration-150 hover:border-ink-3 focus:border-ink user-invalid:border-alarm',
              invalid && 'border-alarm',
              // hide the browser's tiny spin buttons; the big ones replace them
              '[appearance:textfield] [&::-webkit-inner-spin-button]:appearance-none [&::-webkit-outer-spin-button]:appearance-none',
            )}
            {...inputProps}
          />
        </label>
        <button
          type="button"
          className={cn(stepButton, 'left-0.5 rounded-l-[calc(var(--radius-control)-2px)] border-r-2 border-rule-strong')}
          aria-label={`Decrease ${label.toLowerCase()}`}
          aria-controls={id}
          disabled={disabled || (Number.isFinite(current) && current <= min)}
          onClick={() => stepBy(-step)}
        >
          <MinusIcon />
        </button>
        <button
          type="button"
          className={cn(stepButton, 'right-0.5 rounded-r-[calc(var(--radius-control)-2px)] border-l-2 border-rule-strong')}
          aria-label={`Increase ${label.toLowerCase()}`}
          aria-controls={id}
          disabled={disabled || (Number.isFinite(current) && current >= max)}
          onClick={() => stepBy(step)}
        >
          <PlusIcon />
        </button>
      </div>
      {hint && (
        <p id={hintId} className="text-sm text-ink-3">
          {hint}
        </p>
      )}
      <FieldError id={errorId}>{error}</FieldError>
    </div>
  )
}
