/** Locale-aware formatting of dates and numbers (NFR-008). The MVP shows Japanese only. */
const LOCALE = 'ja-JP'

const dateTime = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'medium', timeStyle: 'medium' })
const number = new Intl.NumberFormat(LOCALE)

export const formatDateTime = (iso: string) => dateTime.format(new Date(iso))

export const formatNumber = (value: number) => number.format(value)
