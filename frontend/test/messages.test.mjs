import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'

const keys = (language) =>
  Object.keys(
    JSON.parse(readFileSync(new URL(`../src/messages/messages_${language}.json`, import.meta.url), 'utf8')),
  ).sort()

test('TC-013 (NFR-008): ja and en have the same message keys', () => {
  assert.deepEqual(keys('en'), keys('ja'))
})
