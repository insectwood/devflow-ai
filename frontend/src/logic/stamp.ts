const NAME_MAX = 4
const characters = new Intl.Segmenter('ja', { granularity: 'grapheme' })

/** The name in a stamp: the part before the first space (half or full width), at most four characters. */
export function stampName(displayName: string): { text: string; small: boolean } {
  const [first] = displayName.trim().split(/[ \u3000]/)
  const all = Array.from(characters.segment(first), (part) => part.segment)
  return { text: all.slice(0, NAME_MAX).join(''), small: all.length >= 3 }
}

/** The date in a stamp such as 26.12.26, in the time zone of the browser. */
export function stampDate(iso: string): string {
  const date = new Date(iso)
  return [date.getFullYear() % 100, date.getMonth() + 1, date.getDate()]
    .map((part) => String(part).padStart(2, '0'))
    .join('.')
}
