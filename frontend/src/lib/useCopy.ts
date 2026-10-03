import { useCallback, useEffect, useRef, useState } from 'react'

// navigator.clipboard only exists in secure contexts; phones on the LAN dev server
// (http://192.168.x.x:5173) don't get it, so fall back to execCommand.
function legacyCopy(text: string): boolean {
  // selecting the textarea moves focus; put it back afterwards so keyboard users keep their place
  const previous = document.activeElement instanceof HTMLElement ? document.activeElement : null
  const area = document.createElement('textarea')
  area.value = text
  area.setAttribute('readonly', '')
  area.style.position = 'fixed'
  area.style.opacity = '0'
  document.body.appendChild(area)
  area.select()
  try {
    return document.execCommand('copy')
  } catch {
    return false
  } finally {
    area.remove()
    previous?.focus({ preventScroll: true })
  }
}

/** Copy text to the clipboard; `copied` stays true for `resetMs` after a successful copy. */
export function useCopy(resetMs = 2000) {
  const [copied, setCopied] = useState(false)
  const [failed, setFailed] = useState(false)
  const timer = useRef<number | undefined>(undefined)

  useEffect(() => () => window.clearTimeout(timer.current), [])

  const copy = useCallback(
    async (text: string) => {
      let ok = false
      if (navigator.clipboard && window.isSecureContext) {
        ok = await navigator.clipboard.writeText(text).then(
          () => true,
          () => false,
        )
      }
      if (!ok) ok = legacyCopy(text)
      setCopied(ok)
      setFailed(!ok)
      window.clearTimeout(timer.current)
      timer.current = window.setTimeout(() => {
        setCopied(false)
        setFailed(false)
      }, resetMs)
      return ok
    },
    [resetMs],
  )

  return { copy, copied, failed }
}
