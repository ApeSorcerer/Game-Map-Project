import type { ReactNode, Ref, SelectHTMLAttributes } from 'react'
import { cn } from '../../lib/cn'
import { Field } from './Field'
import { ChevronDownIcon } from './icons'
import { controlClass } from './styles'
import { useFieldIds } from './useFieldIds'

export interface SelectOption {
  value: string
  label: string
  disabled?: boolean
}

export interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'size'> {
  label: ReactNode
  hint?: ReactNode
  error?: ReactNode
  /** Either pass options here or <option> children. */
  options?: SelectOption[]
  className?: string
  selectClassName?: string
  ref?: Ref<HTMLSelectElement>
}

/** Native select (the phone's own picker), styled to match the text fields. */
export function Select({
  label,
  hint,
  error,
  options,
  id: idProp,
  className,
  selectClassName,
  children,
  ...props
}: SelectProps) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  return (
    <Field htmlFor={id} label={label} hint={hint} error={error} hintId={hintId} errorId={errorId} className={className}>
      <span className="relative block">
        <select
          id={id}
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          className={cn(controlClass, 'cursor-pointer appearance-none pr-11', selectClassName)}
          {...props}
        >
          {options?.map((option) => (
            <option key={option.value} value={option.value} disabled={option.disabled}>
              {option.label}
            </option>
          ))}
          {children}
        </select>
        <ChevronDownIcon className="pointer-events-none absolute top-1/2 right-3.5 size-5 -translate-y-1/2 text-ink-2" />
      </span>
    </Field>
  )
}
