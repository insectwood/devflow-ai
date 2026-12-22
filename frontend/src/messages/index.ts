import ja from './messages_ja.json'

export type MessageKey = keyof typeof ja

export function t(key: MessageKey): string {
  return ja[key]
}

/** For message keys sent by the server; unknown keys fall back to a generic error. */
export function tServer(key: string): string {
  return key in ja ? ja[key as MessageKey] : ja['error.internal']
}
