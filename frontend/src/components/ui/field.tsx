import { cva, type VariantProps } from 'class-variance-authority'
import type * as React from 'react'

import { AlertIcon } from '@/components/icons'
import { Label } from '@/components/ui/label'
import { cn } from '@/lib/utils'

/** A group of related fields, e.g. a radio group with its legend. */
function FieldSet({ className, ...props }: React.ComponentProps<'fieldset'>) {
  return <fieldset data-slot="field-set" className={cn('flex flex-col gap-1.5', className)} {...props} />
}

function FieldLegend({ className, ...props }: React.ComponentProps<'legend'>) {
  return (
    <legend data-slot="field-legend" className={cn('mb-1.5 text-base font-bold text-ink-2', className)} {...props} />
  )
}

/** Stack of fields in a form. */
function FieldGroup({ className, ...props }: React.ComponentProps<'div'>) {
  return <div data-slot="field-group" className={cn('flex w-full flex-col gap-5', className)} {...props} />
}

const fieldVariants = cva('flex', {
  variants: {
    orientation: {
      /** Label, control, hint and error stacked. */
      vertical: 'flex-col gap-1.5',
      /** Control beside its label, e.g. a checkbox. */
      horizontal: 'flex-row items-center gap-3',
    },
  },
  defaultVariants: {
    orientation: 'vertical',
  },
})

// no role="group" (unlike upstream shadcn): an unnamed group only adds noise for screen readers
function Field({
  className,
  orientation = 'vertical',
  ...props
}: React.ComponentProps<'div'> & VariantProps<typeof fieldVariants>) {
  return (
    <div
      data-slot="field"
      data-orientation={orientation}
      className={cn(fieldVariants({ orientation }), className)}
      {...props}
    />
  )
}

/** Title and description beside a control (choice cards). A span, so it may sit inside a <label>. */
function FieldContent({ className, ...props }: React.ComponentProps<'span'>) {
  return <span data-slot="field-content" className={cn('flex flex-1 flex-col gap-0.5', className)} {...props} />
}

/**
 * The label element. A column, so it can also wrap its control (label text above the input): put
 * rich label content in a <span> so it stays inline. Controls set their own weight and colour.
 */
function FieldLabel({ className, ...props }: React.ComponentProps<typeof Label>) {
  return <Label data-slot="field-label" className={cn('flex flex-col gap-1.5', className)} {...props} />
}

/** An option's title inside a choice card. A span, so it may sit inside a <label>. */
function FieldTitle({ className, ...props }: React.ComponentProps<'span'>) {
  return (
    <span data-slot="field-title" className={cn('text-lg leading-snug font-bold text-ink', className)} {...props} />
  )
}

/** Hint under a control; link it with aria-describedby. */
function FieldDescription({ className, ...props }: React.ComponentProps<'p'>) {
  return <p data-slot="field-description" className={cn('text-sm text-ink-3', className)} {...props} />
}

/**
 * Always mounted (unlike upstream shadcn) so screen readers announce the message when it appears.
 * Without a message it is empty and visually hidden, so it adds no gap.
 */
function FieldError({ className, children, ...props }: React.ComponentProps<'p'>) {
  return (
    <p
      data-slot="field-error"
      aria-live="polite"
      className={cn('flex items-start gap-1.5 text-sm font-bold text-alarm-strong empty:sr-only', className)}
      {...props}
    >
      {children ? (
        <>
          <AlertIcon className="mt-px size-4 shrink-0" />
          <span>{children}</span>
        </>
      ) : null}
    </p>
  )
}

export { Field, FieldLabel, FieldDescription, FieldError, FieldGroup, FieldLegend, FieldSet, FieldContent, FieldTitle }
