import type { ReactNode } from 'react'

import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useFieldIds } from '@/lib/useFieldIds'

export interface SelectOption<T extends string = string> {
  value: T
  label: string
  disabled?: boolean
}

export interface SelectFieldProps<T extends string = string> {
  label: ReactNode
  hint?: ReactNode
  /** Shown under the select, sets aria-invalid, and is announced. */
  error?: ReactNode
  options: SelectOption<T>[]
  value: T
  onValueChange: (value: T) => void
  disabled?: boolean
  required?: boolean
  /** Submitted with the form (Radix renders a hidden native select for it). */
  name?: string
  /** id of the trigger; generated when omitted. */
  id?: string
  /** Shown while no option is selected. */
  placeholder?: string
  /** Classes for the wrapper. */
  className?: string
}

/**
 * Label, Radix select, hint, and a live error region, laid out like TextField.
 * The label sits beside the trigger (linked with htmlFor) rather than around it: inside a form Radix
 * adds a hidden native <select> next to the trigger, which must not end up inside the label. The
 * look is the same either way (both stack with a 6px gap). Clicking the label clicks the trigger,
 * which focuses it and, like a tap, opens the list.
 */
export function SelectField<T extends string = string>({
  label,
  hint,
  error,
  options,
  value,
  onValueChange,
  disabled,
  required,
  name,
  id: idProp,
  placeholder,
  className,
}: SelectFieldProps<T>) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  return (
    <Field className={className}>
      <FieldLabel htmlFor={id}>
        <span>{label}</span>
      </FieldLabel>
      <Select
        value={value}
        onValueChange={(next) => onValueChange(next as T)}
        disabled={disabled}
        required={required}
        name={name}
      >
        <SelectTrigger id={id} aria-invalid={invalid || undefined} aria-describedby={describedBy}>
          <SelectValue placeholder={placeholder} />
        </SelectTrigger>
        <SelectContent>
          {options.map((option) => (
            <SelectItem key={option.value} value={option.value} disabled={option.disabled}>
              {option.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      {hint && <FieldDescription id={hintId}>{hint}</FieldDescription>}
      <FieldError id={errorId}>{error}</FieldError>
    </Field>
  )
}
