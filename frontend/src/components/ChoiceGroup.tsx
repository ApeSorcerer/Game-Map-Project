import type { ReactNode } from 'react'

import { FieldContent, FieldDescription, FieldError, FieldLegend, FieldSet, FieldTitle } from '@/components/ui/field'
import { Label } from '@/components/ui/label'
import { RadioGroup, RadioGroupItem } from '@/components/ui/radio-group'
import { useFieldIds } from '@/lib/useFieldIds'
import { cn } from '@/lib/utils'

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
 * Radix radio group underneath: Tab lands on the checked card, arrow keys move and check.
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
  const { id: baseId, hintId, errorId, describedBy } = useFieldIds(undefined, hint, error)
  const legendId = `${baseId}-legend`

  return (
    <FieldSet className={className} disabled={disabled} aria-describedby={describedBy}>
      <FieldLegend id={legendId}>{legend}</FieldLegend>
      {/* the radiogroup role doesn't take the fieldset's name, so it points at the legend itself */}
      <RadioGroup
        aria-labelledby={legendId}
        aria-describedby={describedBy}
        name={name ?? baseId}
        value={value}
        onValueChange={(next) => onChange(next as T)}
        disabled={disabled}
      >
        {options.map((option) => {
          const checked = option.value === value
          return (
            <Label
              key={option.value}
              className={cn(
                'relative flex min-h-14 cursor-pointer items-start gap-3 rounded-control border-2 px-3.5 py-3 font-normal transition-colors duration-150',
                checked ? 'border-ink bg-surface' : 'border-rule bg-sunken hover:border-ink-3',
                'has-[:focus-visible]:outline-3 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-ink',
                'has-[:disabled]:cursor-not-allowed has-[:disabled]:opacity-50',
              )}
            >
              <RadioGroupItem
                value={option.value}
                disabled={option.disabled}
                // the whole card shows focus and the disabled state instead
                className="mt-0.5 focus-visible:outline-none disabled:opacity-100"
              />
              <FieldContent>
                <FieldTitle>{option.label}</FieldTitle>
                {option.description && <span className="text-sm text-ink-3">{option.description}</span>}
              </FieldContent>
            </Label>
          )
        })}
      </RadioGroup>
      {hint && <FieldDescription id={hintId}>{hint}</FieldDescription>}
      <FieldError id={errorId}>{error}</FieldError>
    </FieldSet>
  )
}
