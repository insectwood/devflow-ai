import ja from './messages_ja.json'

export type MessageKey = keyof typeof ja

export function t(key: MessageKey): string {
  return ja[key]
}

/** For a code from the server such as a status; an unknown one is shown as it is. */
export function tCode(group: string, code: string): string {
  const key = `${group}.${code}`
  return key in ja ? ja[key as MessageKey] : code
}

/** For message keys sent by the server; unknown keys fall back to a generic error. */
export function tServer(key: string): string {
  return key in ja ? ja[key as MessageKey] : ja['error.internal']
}
