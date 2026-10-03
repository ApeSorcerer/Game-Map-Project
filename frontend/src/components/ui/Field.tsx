import type { ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { AlertIcon } from './icons'

export interface FieldProps {
  /** id of the control the label points at */
  htmlFor: string
  label: ReactNode
  hint?: ReactNode
  error?: ReactNode
  hintId: string
  errorId: string
  className?: string
  children: ReactNode
}

/**
 * Label, control, hint, and a live error region. The control is nested inside the <label>
 * (as well as linked with htmlFor), so tools that look up "the input inside the label" find it.
 * Hint and error stay outside the label so they don't become part of the control's name.
 */
export function Field({ htmlFor, label, hint, error, hintId, errorId, className, children }: FieldProps) {
  return (
    <div className={cn('flex flex-col gap-1.5', className)}>
      <label htmlFor={htmlFor} className="flex flex-col gap-1.5">
        <span className="text-base font-bold text-ink-2">{label}</span>
        {children}
      </label>
      {hint && (
        <p id={hintId} className="text-sm text-ink-3">
          {hint}
        </p>
      )}
      <FieldError id={errorId}>{error}</FieldError>
    </div>
  )
}

/** Always mounted so screen readers announce the message when it appears. */
export function FieldError({ id, children }: { id: string; children?: ReactNode }) {
  return (
    <p id={id} aria-live="polite" className="flex items-start gap-1.5 text-sm font-bold text-alarm-strong empty:sr-only">
      {children ? (
        <>
          <AlertIcon className="mt-px size-4 shrink-0" />
          <span>{children}</span>
        </>
      ) : null}
    </p>
  )
}
