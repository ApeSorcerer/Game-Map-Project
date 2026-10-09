import type { InputHTMLAttributes, ReactNode } from 'react'

import { MinusIcon, PlusIcon } from '@/components/icons'
import { Button } from '@/components/ui/button'
import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { useFieldIds } from '@/lib/useFieldIds'
import { cn } from '@/lib/utils'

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

// square buttons inside the input's 2px border; disabled ones go grey (the whole stepper dims when disabled)
const stepButtonClass =
  'absolute bottom-0.5 size-11 rounded-none bg-surface text-ink transition-[background-color,transform] ' +
  'enabled:hover:bg-sunken enabled:active:scale-[0.94] focus-visible:-outline-offset-4 ' +
  'disabled:text-ink-4 disabled:opacity-100 [&_svg]:size-5'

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
    <Field className={className}>
      <div className={cn('relative w-fit', disabled && 'opacity-50')}>
        <FieldLabel htmlFor={id}>
          <span>{label}</span>
          <Input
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
              'w-46 px-12 text-center font-mono text-xl font-bold tabular-nums user-invalid:border-alarm',
              // the wrapper dims instead
              'disabled:opacity-100',
              // hide the browser's tiny spin buttons; the big ones replace them
              '[appearance:textfield] [&::-webkit-inner-spin-button]:appearance-none [&::-webkit-outer-spin-button]:appearance-none',
            )}
            {...inputProps}
          />
        </FieldLabel>
        <Button
          variant="ghost"
          size="icon"
          className={cn(stepButtonClass, 'left-0.5 rounded-l-[calc(var(--radius-control)-2px)] border-r-2 border-rule-strong')}
          aria-label={`Decrease ${label.toLowerCase()}`}
          aria-controls={id}
          disabled={disabled || (Number.isFinite(current) && current <= min)}
          onClick={() => stepBy(-step)}
        >
          <MinusIcon />
        </Button>
        <Button
          variant="ghost"
          size="icon"
          className={cn(stepButtonClass, 'right-0.5 rounded-r-[calc(var(--radius-control)-2px)] border-l-2 border-rule-strong')}
          aria-label={`Increase ${label.toLowerCase()}`}
          aria-controls={id}
          disabled={disabled || (Number.isFinite(current) && current >= max)}
          onClick={() => stepBy(step)}
        >
          <PlusIcon />
        </Button>
      </div>
      {hint && <FieldDescription id={hintId}>{hint}</FieldDescription>}
      <FieldError id={errorId}>{error}</FieldError>
    </Field>
  )
}
