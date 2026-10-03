import { useRef, useState, type InputHTMLAttributes, type PointerEvent, type ReactNode, type Ref } from 'react'
import { cn } from '../../lib/cn'
import { Field } from './Field'
import { useFieldIds } from './useFieldIds'

export interface RoomCodeInputProps
  extends Omit<InputHTMLAttributes<HTMLInputElement>, 'value' | 'onChange' | 'type' | 'size' | 'children'> {
  label?: ReactNode
  value: string
  /** Receives digits only, at most `length` of them. */
  onChange: (value: string) => void
  /** Called once all digits are entered. */
  onComplete?: (code: string) => void
  length?: number
  hint?: ReactNode
  error?: ReactNode
  className?: string
  ref?: Ref<HTMLInputElement>
}

/**
 * One real <input> (so paste, autofill, form validation, and screen readers just work) drawn as a
 * row of cells that mirror the room code in the lobby: three digits, a gap, three digits.
 * The cells follow the input's selection: tapping a filled cell selects that digit so typing
 * replaces it, and arrow keys / backspace behave like a normal text field.
 * Extra input attributes (required, pattern, placeholder, autoFocus...) go to the input.
 */
export function RoomCodeInput({
  label = 'Room code',
  value,
  onChange,
  onComplete,
  length = 6,
  hint,
  error,
  disabled,
  id: idProp,
  className,
  ref,
  onFocus,
  onBlur,
  ...inputProps
}: RoomCodeInputProps) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  const cellsRef = useRef<HTMLSpanElement>(null)
  const [focused, setFocused] = useState(false)
  const [selection, setSelection] = useState<[number, number]>([0, 0])
  const digits = value.slice(0, length).split('')
  const half = Math.ceil(length / 2)

  const [selStart, selEnd] = selection
  const isRange = selEnd > selStart
  const caret = Math.min(selStart, length - 1)

  function syncSelection(el: HTMLInputElement) {
    setSelection([el.selectionStart ?? el.value.length, el.selectionEnd ?? el.value.length])
  }

  function handleChange(el: HTMLInputElement) {
    const next = el.value.replace(/\D/g, '').slice(0, length)
    onChange(next)
    syncSelection(el)
    if (next.length === length && value.length !== length) onComplete?.(next)
  }

  // map a tap to the cell under it: a filled cell gets selected (type to replace), an empty one puts the caret at the end
  function selectCellAt(event: PointerEvent<HTMLInputElement>) {
    const el = event.currentTarget
    const cells = cellsRef.current?.children
    if (!cells) return
    let index = el.value.length
    for (let i = 0; i < cells.length; i++) {
      const rect = cells[i].getBoundingClientRect()
      if (event.clientX >= rect.left - 4 && event.clientX <= rect.right + 4) index = i
    }
    requestAnimationFrame(() => {
      if (index < el.value.length) el.setSelectionRange(index, index + 1)
      else el.setSelectionRange(el.value.length, el.value.length)
      syncSelection(el)
    })
  }

  return (
    <Field htmlFor={id} label={label} hint={hint} error={error} hintId={hintId} errorId={errorId} className={className}>
      <span className={cn('group relative block w-full max-w-[21rem]', disabled && 'opacity-50')}>
        <span ref={cellsRef} aria-hidden="true" className="flex items-center gap-1.5">
          {Array.from({ length }, (_, i) => {
            const selected = focused && (isRange ? i >= selStart && i < selEnd : i === caret)
            return (
              <span
                key={i}
                className={cn(
                  'relative flex h-16 min-w-0 flex-1 items-center justify-center rounded-control border-2 font-mono text-3xl font-bold text-ink tabular-nums transition-colors duration-150',
                  isRange && selected ? 'bg-beacon-soft' : 'bg-sunken',
                  invalid
                    ? 'border-alarm'
                    : selected
                      ? 'border-ink'
                      : 'border-rule-strong group-has-[input:user-invalid]:border-alarm',
                  i === half && 'ml-2.5',
                )}
              >
                {digits[i] ?? ''}
                {selected && !isRange && i >= digits.length && (
                  <span className="absolute bottom-3 h-0.5 w-5 animate-pulse rounded-full bg-ink" />
                )}
              </span>
            )
          })}
        </span>
        <input
          ref={ref}
          id={id}
          type="text"
          inputMode="numeric"
          autoComplete="off"
          enterKeyHint="go"
          spellCheck={false}
          disabled={disabled}
          value={value}
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          onChange={(event) => handleChange(event.currentTarget)}
          onSelect={(event) => syncSelection(event.currentTarget)}
          onPointerUp={selectCellAt}
          onFocus={(event) => {
            setFocused(true)
            syncSelection(event.currentTarget)
            onFocus?.(event)
          }}
          onBlur={(event) => {
            setFocused(false)
            onBlur?.(event)
          }}
          className={cn(
            'absolute inset-0 size-full cursor-text rounded-control bg-transparent text-transparent caret-transparent opacity-0',
            'focus-visible:opacity-100 focus-visible:outline-3 focus-visible:outline-offset-4 focus-visible:outline-ink',
            'selection:bg-transparent placeholder:text-transparent disabled:cursor-not-allowed',
          )}
          {...inputProps}
        />
      </span>
    </Field>
  )
}
