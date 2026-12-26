import { useCallback, useLayoutEffect, useRef } from 'react'

/**
 * Whether what was asked for {@code id} still belongs to the screen that is shown. A page stays mounted
 * while the ID in its URL changes, so an answer for the previous one can arrive late.
 */
export function useIsCurrent(id: string) {
  const current = useRef(id)
  useLayoutEffect(() => {
    current.current = id
  })
  return useCallback((asked: string) => current.current === asked, [])
}
