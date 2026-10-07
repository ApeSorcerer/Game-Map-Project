import type { ReactNode } from 'react'
import { Wordmark } from '@/components/ControlFlag'

export interface AppShellProps {
  /** Right side of the header, e.g. Leave room */
  actions?: ReactNode
  children: ReactNode
}

/** Header with the wordmark as the page's <h1>, and a centred content column. */
export function AppShell({ actions, children }: AppShellProps) {
  return (
    <div className="flex min-h-dvh flex-col">
      <header className="mx-auto flex w-full max-w-6xl items-center justify-between gap-4 pl-[max(1rem,env(safe-area-inset-left))] pr-[max(1rem,env(safe-area-inset-right))] pt-[max(1rem,env(safe-area-inset-top))] pb-4 sm:pl-[max(1.5rem,env(safe-area-inset-left))] sm:pr-[max(1.5rem,env(safe-area-inset-right))] sm:pt-6 lg:px-8">
        <h1>
          <Wordmark />
        </h1>
        {actions}
      </header>
      <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col pl-[max(1rem,env(safe-area-inset-left))] pr-[max(1rem,env(safe-area-inset-right))] pt-2 pb-10 sm:pl-[max(1.5rem,env(safe-area-inset-left))] sm:pr-[max(1.5rem,env(safe-area-inset-right))] sm:pt-6 lg:px-8">
        {children}
      </main>
    </div>
  )
}
