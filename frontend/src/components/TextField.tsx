import type { InputHTMLAttributes, ReactNode, Ref } from 'react'

import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { useFieldIds } from '@/lib/useFieldIds'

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

/**
 * Label, input, hint, and a live error region. The input is nested inside the <label> (as well as
 * linked with htmlFor), so tools that look up "the input inside the label" find it. Hint and error
 * stay outside the label so they don't become part of the input's name.
 */
export function TextField({ label, hint, error, id: idProp, className, inputClassName, ...props }: TextFieldProps) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  return (
    <Field className={className}>
      <FieldLabel htmlFor={id}>
        <span>{label}</span>
        <Input
          id={id}
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          className={inputClassName}
          {...props}
        />
      </FieldLabel>
      {hint && <FieldDescription id={hintId}>{hint}</FieldDescription>}
      <FieldError id={errorId}>{error}</FieldError>
    </Field>
  )
}
