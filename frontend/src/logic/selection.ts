/**
 * The candidates chosen for one requirement. A draft exists only while it differs from what is saved;
 * without one the saved state is shown, also after someone else changed it.
 */
export type Draft = ReadonlySet<string> | undefined

interface Saved {
  id: string
  adopted: boolean
}

export function chosen(candidates: Saved[], draft: Draft): ReadonlySet<string> {
  return draft ?? new Set(candidates.filter((c) => c.adopted).map((c) => c.id))
}

export function isChanged(candidates: Saved[], draft: Draft): boolean {
  const selected = chosen(candidates, draft)
  return candidates.some((c) => selected.has(c.id) !== c.adopted)
}

export function toggle(candidates: Saved[], draft: Draft, id: string): Draft {
  const next = new Set(chosen(candidates, draft))
  if (!next.delete(id)) {
    next.add(id)
  }
  return isChanged(candidates, next) ? next : undefined
}
