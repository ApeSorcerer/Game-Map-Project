import { RadioGroup as RadioGroupPrimitive } from 'radix-ui'
import type * as React from 'react'

import { cn } from '@/lib/utils'

/** Radix radio group: Tab lands on the checked item, arrow keys move and check. */
function RadioGroup({ className, ...props }: React.ComponentProps<typeof RadioGroupPrimitive.Root>) {
  return <RadioGroupPrimitive.Root data-slot="radio-group" className={cn('grid w-full gap-2', className)} {...props} />
}

/**
 * Round radio. Checked is an ink fill with a surface-coloured inset ring, so it needs no
 * indicator element and reads the same in both themes.
 */
function RadioGroupItem({ className, ...props }: React.ComponentProps<typeof RadioGroupPrimitive.Item>) {
  return (
    <RadioGroupPrimitive.Item
      data-slot="radio-group-item"
      className={cn(
        'aspect-square size-5 shrink-0 cursor-pointer rounded-full border-2 border-rule-strong bg-surface',
        'transition-[background-color,box-shadow] duration-150',
        'data-checked:border-ink data-checked:bg-ink data-checked:shadow-[inset_0_0_0_3px_var(--color-surface)]',
        'disabled:cursor-not-allowed disabled:opacity-50',
        className,
      )}
      {...props}
    />
  )
}

export { RadioGroup, RadioGroupItem }
