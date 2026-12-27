// TC-111 (NFR-001): looks for API keys in every file of the application jar, jars inside it included, and for
// the variable names of .env.example in the files that are sent to the browser. A found key is never printed whole.
import { readFileSync } from 'node:fs'
import { inflateRawSync } from 'node:zlib'

const [jarPath, envExamplePath] = process.argv.slice(2)
const names = readFileSync(envExamplePath, 'utf8').match(/^[A-Z][A-Z0-9_]*(?==)/gm)
const KEYS = /sk-ant-[A-Za-z0-9_-]{8,}|sk-[A-Za-z0-9]{32,}|AKIA[0-9A-Z]{16}|gh[pousr]_[A-Za-z0-9]{36,}/g
const BROWSER_FILE = /(^|\/)static\/.*\.(js|css|html|map|json)$/

/** The entries of a zip archive, read from its central directory. */
function* entries(zip) {
  let end = zip.length - 22
  while (end >= 0 && zip.readUInt32LE(end) !== 0x06054b50) end--
  if (end < 0) throw new Error('Not a zip archive')
  const count = zip.readUInt16LE(end + 10)
  let at = zip.readUInt32LE(end + 16)
  if (count === 0xffff || at === 0xffffffff) throw new Error('ZIP64 is not supported; nothing can be said')
  for (let i = 0; i < count; i++) {
    const method = zip.readUInt16LE(at + 10)
    const size = zip.readUInt32LE(at + 20)
    const nameLength = zip.readUInt16LE(at + 28)
    const local = zip.readUInt32LE(at + 42)
    const name = zip.toString('utf8', at + 46, at + 46 + nameLength)
    at += 46 + nameLength + zip.readUInt16LE(at + 30) + zip.readUInt16LE(at + 32)
    if (name.endsWith('/')) continue
    const start = local + 30 + zip.readUInt16LE(local + 26) + zip.readUInt16LE(local + 28)
    const data = zip.subarray(start, start + size)
    if (method !== 0 && method !== 8) throw new Error(`Unsupported compression in ${name}`)
    yield [name, method === 0 ? data : inflateRawSync(data)]
  }
}

const count = { files: 0, jars: 0, browserFiles: 0 }
const found = []

function scan(archive, prefix) {
  for (const [name, data] of entries(archive)) {
    const path = prefix + name
    if (/\.(jar|zip|war)$/i.test(name)) {
      count.jars++
      scan(data, `${path}!/`)
      continue
    }
    count.files++
    const text = data.toString('latin1')
    for (const key of text.match(KEYS) ?? []) found.push(`key ${key.slice(0, 7)}… in ${path}`)
    if (BROWSER_FILE.test(path)) {
      count.browserFiles++
      for (const variable of names) {
        if (text.includes(variable)) found.push(`variable name ${variable} in ${path}`)
      }
    }
  }
}

scan(readFileSync(jarPath), '')
console.log(`Scanned ${count.files} files, ${count.jars} nested archives, ${count.browserFiles} browser files.`)
if (count.browserFiles === 0) {
  console.log('FAIL: no browser file was found, so the frontend was not checked.')
  process.exitCode = 1
} else if (found.length > 0) {
  for (const line of found) console.log(line)
  console.log(`FAIL: ${found.length} findings.`)
  process.exitCode = 1
} else {
  console.log(`PASS: no API key, and none of ${names.join(', ')} in the browser files.`)
}
