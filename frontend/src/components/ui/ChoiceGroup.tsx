import type { ReactNode } from 'react'
import { useId } from 'react'
import { cn } from '../../lib/cn'
import { FieldError } from './Field'

export interface Choice<T extends string> {
  value: T
  label: string
  description?: ReactNode
  disabled?: boolean
}

export interface ChoiceGroupProps<T extends string> {
  legend: ReactNode
  /** Radio group name; generated when omitted. */
  name?: string
  value: T
  onChange: (value: T) => void
  options: Choice<T>[]
  hint?: ReactNode
  error?: ReactNode
  disabled?: boolean
  className?: string
}

/**
 * Radio cards: every option and its explanation visible at once, each a full-width touch target.
 * Better than a select when there are 2-4 options that need a sentence of explanation.
 */
export function ChoiceGroup<T extends string>({
  legend,
  name,
  value,
  onChange,
  options,
  hint,
  error,
  disabled,
  className,
}: ChoiceGroupProps<T>) {
  const baseId = useId()
  const groupName = name ?? baseId
  const hintId = `${baseId}-hint`
  const errorId = `${baseId}-error`
  const describedBy = [hint ? hintId : null, error ? errorId : null].filter(Boolean).join(' ') || undefined

  return (
    <fieldset
      className={cn('flex flex-col gap-1.5', className)}
      disabled={disabled}
      aria-describedby={describedBy}
    >
      <legend className="mb-1.5 text-base font-bold text-ink-2">{legend}</legend>
      <div className="flex flex-col gap-2">
        {options.map((option) => {
          const checked = option.value === value
          return (
            <label
              key={option.value}
              className={cn(
                'flex min-h-14 cursor-pointer items-start gap-3 rounded-control border-2 px-3.5 py-3 transition-colors duration-150',
                checked ? 'border-ink bg-surface' : 'border-rule bg-sunken hover:border-ink-3',
                'has-[:focus-visible]:outline-3 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-ink',
                'has-[:disabled]:cursor-not-allowed has-[:disabled]:opacity-50',
              )}
            >
              <input
                type="radio"
                name={groupName}
                value={option.value}
                checked={checked}
                disabled={option.disabled}
                onChange={() => onChange(option.value)}
                className={cn(
                  'mt-0.5 size-5 shrink-0 cursor-pointer appearance-none rounded-full border-2 border-rule-strong bg-surface',
                  'transition-[background-color,box-shadow] duration-150',
                  'checked:border-ink checked:bg-ink checked:shadow-[inset_0_0_0_3px_var(--color-surface)]',
                  // the whole card shows focus instead
                  'focus-visible:outline-none',
                )}
              />
              <span className="flex flex-col gap-0.5">
                <span className="text-lg leading-snug font-bold text-ink">{option.label}</span>
                {option.description && <span className="text-sm text-ink-3">{option.description}</span>}
              </span>
            </label>
          )
        })}
      </div>
      {hint && (
        <p id={hintId} className="text-sm text-ink-3">
          {hint}
        </p>
      )}
      <FieldError id={errorId}>{error}</FieldError>
    </fieldset>
  )
}
