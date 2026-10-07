import { OTPInput, OTPInputContext } from 'input-otp'
import * as React from 'react'

import { MinusIcon } from '@/components/icons'
import { cn } from '@/lib/utils'

/**
 * One real, transparent <input> laid over a row of slots that mirror its value and selection
 * (input-otp). It forces `outline: 0` on that input, so the focus ring is drawn around the whole row.
 */
function InputOTP({
  className,
  containerClassName,
  ...props
}: React.ComponentProps<typeof OTPInput> & {
  containerClassName?: string
}) {
  return (
    <OTPInput
      data-slot="input-otp"
      containerClassName={cn(
        'group/input-otp flex items-center gap-1.5 rounded-control has-disabled:opacity-50',
        'has-[input:focus-visible]:outline-3 has-[input:focus-visible]:outline-offset-4 has-[input:focus-visible]:outline-ink',
        containerClassName,
      )}
      spellCheck={false}
      className={cn('disabled:cursor-not-allowed', className)}
      {...props}
    />
  )
}

/** Slots in a group share the row's width equally. */
function InputOTPGroup({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div data-slot="input-otp-group" className={cn('flex min-w-0 flex-1 items-center gap-1.5', className)} {...props} />
  )
}

/**
 * One character cell. The active cell gets an ink border; a selected digit (which typing replaces) is
 * tinted; an empty active cell shows the caret as an underline. Pass aria-invalid to mark it red.
 */
function InputOTPSlot({ index, className, ...props }: React.ComponentProps<'div'> & { index: number }) {
  const inputOTPContext = React.useContext(OTPInputContext)
  const { char, hasFakeCaret, isActive } = inputOTPContext?.slots[index] ?? {}

  return (
    <div
      data-slot="input-otp-slot"
      data-active={isActive}
      data-filled={char != null}
      className={cn(
        'relative flex h-16 min-w-0 flex-1 items-center justify-center rounded-control border-2 border-rule-strong bg-sunken',
        'font-mono text-3xl font-bold text-ink tabular-nums transition-colors duration-150',
        'data-[active=true]:data-[filled=true]:bg-beacon-soft data-[active=true]:not-aria-invalid:border-ink aria-invalid:border-alarm',
        // native validation (required, minLength) failed after the user interacted: every cell but the active one
        'not-data-[active=true]:group-has-[input:user-invalid]/input-otp:border-alarm',
        className,
      )}
      {...props}
    >
      {char}
      {hasFakeCaret && <span className="absolute bottom-3 h-0.5 w-5 animate-pulse rounded-full bg-ink" />}
    </div>
  )
}

/** A visible divider between groups; the room code input uses a plain gap instead. */
function InputOTPSeparator(props: React.ComponentProps<'div'>) {
  return (
    <div data-slot="input-otp-separator" className="flex items-center text-ink-3" role="separator" {...props}>
      <MinusIcon className="size-5" />
    </div>
  )
}

export { InputOTP, InputOTPGroup, InputOTPSlot, InputOTPSeparator }
