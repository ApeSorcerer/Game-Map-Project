import type { InputHTMLAttributes, PointerEvent, ReactNode, Ref } from 'react'

import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'
import { InputOTP, InputOTPGroup, InputOTPSlot } from '@/components/ui/input-otp'
import { useFieldIds } from '@/lib/useFieldIds'

export interface RoomCodeInputProps
  extends Omit<
    InputHTMLAttributes<HTMLInputElement>,
    'value' | 'onChange' | 'type' | 'size' | 'children' | 'pattern' | 'maxLength' | 'minLength'
  > {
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

// pasting "482 913" or "Room 482913" keeps just the digits
const digitsOnly = (text: string) => text.replace(/\D/g, '')

/**
 * Digits only. input-otp tests every partial value against it (the optional group matches nothing),
 * while the browser anchors a native pattern to the whole value and so accepts exactly `length`
 * digits: a short code fails validation on submit whether it was typed or pasted.
 */
const codePattern = (length: number) => `^(?=\\d*$)(?:\\d{${length}})?`

/**
 * One real <input> (so paste, autofill, form validation, and screen readers just work) drawn as a
 * row of cells that mirror the room code in the lobby: three digits, a gap, three digits.
 * The cells follow the input's selection (input-otp): tapping a filled cell selects that digit so
 * typing replaces it, and arrow keys / backspace move through the digits.
 * Extra input attributes (required, placeholder, autoFocus, enterKeyHint...) go to the input; the
 * digits-only pattern and the length limits come from `length`.
 */
export function RoomCodeInput({
  label = 'Room code',
  value,
  onChange,
  onComplete,
  length = 6,
  hint,
  error,
  id: idProp,
  className,
  onPointerUp,
  ...inputProps
}: RoomCodeInputProps) {
  const { id, hintId, errorId, describedBy, invalid } = useFieldIds(idProp, hint, error)
  const half = Math.ceil(length / 2)

  // map a tap to the cell under it: a filled cell gets selected (type to replace), an empty one puts
  // the caret at the end; input-otp's selectionchange listener then mirrors it in the cells
  function selectCellAt(event: PointerEvent<HTMLInputElement>) {
    const el = event.currentTarget
    const slots = el.closest('[data-input-otp-container]')?.querySelectorAll('[data-slot="input-otp-slot"]')
    if (!slots) return
    let index = el.value.length
    slots.forEach((slot, i) => {
      const rect = slot.getBoundingClientRect()
      if (event.clientX >= rect.left - 4 && event.clientX <= rect.right + 4) index = i
    })
    requestAnimationFrame(() => {
      if (index < el.value.length) el.setSelectionRange(index, index + 1)
      else el.setSelectionRange(el.value.length, el.value.length)
    })
  }

  const slot = (i: number) => <InputOTPSlot key={i} index={i} aria-invalid={invalid || undefined} />

  return (
    <Field className={className}>
      <FieldLabel htmlFor={id}>
        <span>{label}</span>
        <InputOTP
          id={id}
          inputMode="numeric"
          autoComplete="off"
          enterKeyHint="go"
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          {...inputProps}
          value={value}
          onChange={onChange}
          onComplete={onComplete}
          maxLength={length}
          minLength={length}
          pattern={codePattern(length)}
          pasteTransformer={digitsOnly}
          // a room code is not a credential; don't widen the input for password manager badges
          pushPasswordManagerStrategy="none"
          onPointerUp={(event) => {
            selectCellAt(event)
            onPointerUp?.(event)
          }}
          containerClassName="w-full max-w-[21rem]"
        >
          {/* the input carries the value for assistive tech; the cells are only its picture */}
          <InputOTPGroup aria-hidden="true">{Array.from({ length: half }, (_, i) => slot(i))}</InputOTPGroup>
          <InputOTPGroup aria-hidden="true" className="ml-2.5">
            {Array.from({ length: length - half }, (_, i) => slot(half + i))}
          </InputOTPGroup>
        </InputOTP>
      </FieldLabel>
      {hint && <FieldDescription id={hintId}>{hint}</FieldDescription>}
      <FieldError id={errorId}>{error}</FieldError>
    </Field>
  )
}
