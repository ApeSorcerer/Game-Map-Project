import { Select as SelectPrimitive } from 'radix-ui'
import type * as React from 'react'

import { CheckIcon, ChevronDownIcon, ChevronUpIcon } from '@/components/icons'
import { cn } from '@/lib/utils'

function Select(props: React.ComponentProps<typeof SelectPrimitive.Root>) {
  return <SelectPrimitive.Root data-slot="select" {...props} />
}

function SelectGroup(props: React.ComponentProps<typeof SelectPrimitive.Group>) {
  return <SelectPrimitive.Group data-slot="select-group" {...props} />
}

function SelectValue(props: React.ComponentProps<typeof SelectPrimitive.Value>) {
  return <SelectPrimitive.Value data-slot="select-value" {...props} />
}

/**
 * Looks like the text inputs (and the native select it replaced): text starts 16px in, the chevron
 * ends 14px from the edge. The border stays ink while the list is open, as it would on a focused select.
 */
function SelectTrigger({ className, children, ...props }: React.ComponentProps<typeof SelectPrimitive.Trigger>) {
  return (
    <SelectPrimitive.Trigger
      data-slot="select-trigger"
      className={cn(
        'flex h-12 w-full items-center justify-between gap-3 rounded-control border-2 border-rule-strong bg-sunken pr-3 pl-3.5',
        'text-left text-lg font-normal whitespace-nowrap text-ink data-placeholder:text-ink-4',
        'transition-colors duration-150 hover:border-ink-3 focus:border-ink data-open:border-ink aria-invalid:border-alarm',
        'disabled:cursor-not-allowed disabled:opacity-50',
        // a long value is clipped like a native select's, without an ellipsis
        '*:data-[slot=select-value]:overflow-hidden',
        className,
      )}
      {...props}
    >
      {children}
      <SelectPrimitive.Icon asChild>
        <ChevronDownIcon className="pointer-events-none size-5 shrink-0 text-ink-2" />
      </SelectPrimitive.Icon>
    </SelectPrimitive.Trigger>
  )
}

/** Opens below the trigger (popper), at least as wide as it, on the raised surface used over the map. */
function SelectContent({
  className,
  children,
  position = 'popper',
  align = 'start',
  sideOffset = 4,
  ...props
}: React.ComponentProps<typeof SelectPrimitive.Content>) {
  return (
    <SelectPrimitive.Portal>
      <SelectPrimitive.Content
        data-slot="select-content"
        data-align-trigger={position === 'item-aligned'}
        className={cn(
          'relative z-50 max-h-(--radix-select-content-available-height) max-w-(--radix-select-content-available-width) min-w-(--radix-select-trigger-width)',
          'origin-(--radix-select-content-transform-origin) overflow-x-hidden overflow-y-auto rounded-control bg-raised text-ink shadow-float',
          'duration-150 ease-snap data-open:animate-in data-open:fade-in-0 data-open:zoom-in-95',
          'data-closed:animate-out data-closed:fade-out-0 data-closed:zoom-out-95 data-[align-trigger=true]:animate-none',
          className,
        )}
        position={position}
        align={align}
        sideOffset={sideOffset}
        {...props}
      >
        <SelectScrollUpButton />
        <SelectPrimitive.Viewport data-position={position} className="p-1.5">
          {children}
        </SelectPrimitive.Viewport>
        <SelectScrollDownButton />
      </SelectPrimitive.Content>
    </SelectPrimitive.Portal>
  )
}

function SelectLabel({ className, ...props }: React.ComponentProps<typeof SelectPrimitive.Label>) {
  return (
    <SelectPrimitive.Label
      data-slot="select-label"
      className={cn('px-2.5 pt-2 pb-1 text-sm font-bold text-ink-3', className)}
      {...props}
    />
  )
}

/**
 * Same height and type size as the trigger; text lines up with the trigger's text and the check
 * with its chevron. The highlight follows the pointer and the arrow keys; keyboard focus also gets
 * the global ring, inset (like the player list rows) so the list doesn't clip it.
 */
function SelectItem({ className, children, ...props }: React.ComponentProps<typeof SelectPrimitive.Item>) {
  return (
    <SelectPrimitive.Item
      data-slot="select-item"
      className={cn(
        'relative flex min-h-12 w-full cursor-default scroll-my-1.5 items-center rounded-[calc(var(--radius-control)-2px)] py-2 pr-10 pl-2.5',
        'text-lg text-ink select-none data-checked:font-bold data-highlighted:bg-sunken focus-visible:-outline-offset-3',
        'data-disabled:pointer-events-none data-disabled:text-ink-4',
        className,
      )}
      {...props}
    >
      <span className="pointer-events-none absolute right-2 flex size-5 items-center justify-center">
        <SelectPrimitive.ItemIndicator>
          <CheckIcon className="size-5" />
        </SelectPrimitive.ItemIndicator>
      </span>
      <SelectPrimitive.ItemText>{children}</SelectPrimitive.ItemText>
    </SelectPrimitive.Item>
  )
}

function SelectSeparator({ className, ...props }: React.ComponentProps<typeof SelectPrimitive.Separator>) {
  return (
    <SelectPrimitive.Separator
      data-slot="select-separator"
      className={cn('pointer-events-none -mx-1.5 my-1.5 h-px bg-rule', className)}
      {...props}
    />
  )
}

function SelectScrollUpButton({ className, ...props }: React.ComponentProps<typeof SelectPrimitive.ScrollUpButton>) {
  return (
    <SelectPrimitive.ScrollUpButton
      data-slot="select-scroll-up-button"
      className={cn('z-10 flex cursor-default items-center justify-center bg-raised py-1 text-ink-2', className)}
      {...props}
    >
      <ChevronUpIcon className="size-5" />
    </SelectPrimitive.ScrollUpButton>
  )
}

function SelectScrollDownButton({
  className,
  ...props
}: React.ComponentProps<typeof SelectPrimitive.ScrollDownButton>) {
  return (
    <SelectPrimitive.ScrollDownButton
      data-slot="select-scroll-down-button"
      className={cn('z-10 flex cursor-default items-center justify-center bg-raised py-1 text-ink-2', className)}
      {...props}
    >
      <ChevronDownIcon className="size-5" />
    </SelectPrimitive.ScrollDownButton>
  )
}

export {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectLabel,
  SelectScrollDownButton,
  SelectScrollUpButton,
  SelectSeparator,
  SelectTrigger,
  SelectValue,
}
