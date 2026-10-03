import type { InputHTMLAttributes, ReactNode, Ref } from 'react'
import { cn } from '../../lib/cn'
import { Field } from './Field'
import { controlClass } from './styles'
import { useFieldIds } from './useFieldIds'

export interface TextFieldProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'size'> {
  label: ReactNode
  hint?: ReactNode
  /** Shown under the input, sets aria-invalid, and is announced. */
  error?: ReactNode
  /** Classes for the wrapper; use `inputClassName` for the input itself. */
  className?: string
  inputClassName?: string
  ref?: Ref<HTMLInputElement>
}

export function TextField({ label, hint, error, id: idProp, className, inputClassName, ...props }: TextFieldProps) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  return (
    <Field htmlFor={id} label={label} hint={hint} error={error} hintId={hintId} errorId={errorId} className={className}>
      <input
        id={id}
        aria-invalid={invalid || undefined}
        aria-describedby={describedBy}
        className={cn(controlClass, inputClassName)}
        {...props}
      />
    </Field>
  )
}
