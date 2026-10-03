import { useId, type ReactNode } from 'react'

/** Ids for a labelled control plus the aria-describedby list for its hint and error. */
export function useFieldIds(idProp: string | undefined, hint?: ReactNode, error?: ReactNode) {
  const generated = useId()
  const id = idProp ?? generated
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = [hint ? hintId : null, error ? errorId : null].filter(Boolean).join(' ') || undefined
  return { id, hintId, errorId, describedBy, invalid: Boolean(error) }
}
