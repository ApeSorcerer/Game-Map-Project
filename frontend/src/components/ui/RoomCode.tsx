import { useState, type ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { useCopy } from '../../lib/useCopy'
import { Button } from './Button'
import { ControlFlag } from './ControlFlag'
import { IconButton } from './IconButton'
import { CheckIcon, CopyIcon, LinkIcon, ShareIcon } from './icons'
import { eyebrowClass } from './styles'

export interface RoomCodeProps {
  code: string
  /** Full join link, e.g. roomLink(code). Enables Share / Copy link. */
  shareUrl?: string
  /** `lg`: the lobby's control card. `sm`: one line for the map HUD. */
  size?: 'lg' | 'sm'
  /** lg only: heading level of the "Room 123456" heading */
  headingLevel?: 2 | 3
  /** lg only: small label at the top left, next to the flag */
  eyebrow?: ReactNode
  /** lg only: shown at the top right, e.g. <ConnectionStatus /> */
  status?: ReactNode
  /** lg only: one line under the code */
  hint?: ReactNode
  className?: string
}

/**
 * Digits drawn as two groups ("482 913") for reading aloud, without a space character,
 * so the text content stays "482913" (copying, find-in-page and tests see the real code).
 */
function GroupedDigits({ code }: { code: string }) {
  const half = Math.ceil(code.length / 2)
  if (code.length <= 4) return <>{code}</>
  return (
    <>
      {code.slice(0, half)}
      <span className="ml-[0.35em]">{code.slice(half)}</span>
    </>
  )
}

/** Screen readers get the digits one by one instead of "four hundred eighty-two thousand..." */
function spoken(code: string) {
  return code.split('').join(' ')
}

const canShare = () => typeof navigator !== 'undefined' && typeof navigator.share === 'function' && window.isSecureContext

/**
 * The room code as an orienteering control card: flag, huge digits, and copy/share actions.
 * Copy works without HTTPS (falls back to execCommand); Share appears only where the browser supports it.
 */
export function RoomCode({
  code,
  shareUrl,
  size = 'lg',
  headingLevel = 2,
  eyebrow = 'Invite',
  status,
  hint,
  className,
}: RoomCodeProps) {
  const codeCopy = useCopy()
  const linkCopy = useCopy()
  const [shared, setShared] = useState(false)

  async function share() {
    if (!shareUrl) return
    try {
      await navigator.share({ title: 'Join my Game Map room', text: `Room code ${code}`, url: shareUrl })
      setShared(true)
    } catch {
      // dismissed the share sheet: nothing to report
    }
  }

  const announcement = codeCopy.copied
    ? 'Room code copied'
    : linkCopy.copied
      ? 'Room link copied'
      : codeCopy.failed || linkCopy.failed
        ? linkCopy.failed
          ? 'Could not copy. Select the room link and copy it manually.'
          : 'Could not copy. Select the code and copy it manually.'
        : shared
          ? 'Room link shared'
          : ''

  const live = (
    <span aria-live="polite" className="sr-only">
      {announcement}
    </span>
  )

  if (size === 'sm') {
    return (
      <div className={cn('inline-flex items-center gap-2', className)}>
        <ControlFlag className="size-4" />
        <p className="font-mono text-lg leading-none font-bold tracking-[0.04em] whitespace-nowrap text-ink tabular-nums">
          <span className="sr-only">Room </span>
          <span aria-hidden="true">
            <GroupedDigits code={code} />
          </span>
          <span className="sr-only">{spoken(code)}</span>
        </p>
        <IconButton
          variant="plain"
          size="md"
          label={codeCopy.copied ? 'Room code copied' : 'Copy room code'}
          onClick={() => codeCopy.copy(code)}
          className="-my-2 -mr-1 size-10 [&_svg]:size-5"
        >
          {codeCopy.copied ? <CheckIcon className="text-go-strong" /> : <CopyIcon />}
        </IconButton>
        {live}
      </div>
    )
  }

  const Heading = headingLevel === 2 ? 'h2' : 'h3'
  const nativeShare = shareUrl && canShare()

  return (
    <div className={cn('flex flex-col gap-4 rounded-card bg-surface p-4 shadow-lift sm:p-6', className)}>
      <div className="flex min-h-10 flex-wrap items-center justify-between gap-x-4 gap-y-2">
        <p className="flex items-center gap-2.5">
          <ControlFlag className="size-6" />
          <span className={eyebrowClass}>{eyebrow}</span>
        </p>
        {status}
      </div>

      {/* inline children only, so the heading's text reads "Room 482913" */}
      <Heading aria-label={`Room ${spoken(code)}`} className="leading-none text-ink">
        <span className="mr-1 font-display text-xl font-extrabold font-stretch-semi-expanded text-ink-3">Room</span>{' '}
        <span className="font-mono text-[3.25rem] font-bold tracking-[0.06em] whitespace-nowrap tabular-nums select-all sm:text-6xl">
          <GroupedDigits code={code} />
        </span>
      </Heading>

      {hint && <p className="-mt-1 text-ink-3">{hint}</p>}

      <div className="flex flex-wrap gap-2">
        <Button
          variant="secondary"
          size="sm"
          icon={codeCopy.copied ? <CheckIcon className="size-5" /> : <CopyIcon className="size-5" />}
          onClick={() => codeCopy.copy(code)}
          className="min-w-35"
        >
          {codeCopy.copied ? 'Copied' : 'Copy code'}
        </Button>
        {shareUrl && (
          <Button
            variant="secondary"
            size="sm"
            icon={linkCopy.copied ? <CheckIcon className="size-5" /> : <LinkIcon className="size-5" />}
            onClick={() => linkCopy.copy(shareUrl)}
            className="min-w-35"
          >
            {linkCopy.copied ? 'Copied' : 'Copy link'}
          </Button>
        )}
        {nativeShare && (
          <Button variant="secondary" size="sm" icon={<ShareIcon className="size-5" />} onClick={share}>
            Share
          </Button>
        )}
      </div>

      {shareUrl && (
        <p className="font-mono text-sm break-all text-ink-3 select-all">{shareUrl}</p>
      )}
      {(codeCopy.failed || linkCopy.failed) && (
        <p className="text-sm font-bold text-alarm-strong">
          {linkCopy.failed
            ? "Couldn't copy. Select the room link below and copy it manually."
            : "Couldn't copy. Select the code and copy it manually."}
        </p>
      )}
      {live}
    </div>
  )
}
