// Demo data (NFR-005): four accounts, one project and the 30 fictional sample requirements, through the API only.
// Run with: docker compose --profile demo run --rm demo
// When the project is already there, nothing is changed.
import { readFileSync } from 'node:fs'
import { ACCOUNTS, ApiError, PROJECT_NAME, client, demoPassword, waitForApp } from './client.mjs'

const baseUrl = process.env.BASE_URL ?? 'http://localhost:8080'
const samplePath = process.env.SAMPLE
  ?? new URL('../../tests/eval/samples/order-management-requirements.json', import.meta.url)

async function signedUp(account, password) {
  try {
    await client(baseUrl).post('/api/auth/signup', {
      login_id: account.loginId,
      password,
      display_name: account.displayName,
    })
  } catch (error) {
    if (!(error instanceof ApiError && error.status === 409)) throw error
  }
  try {
    const session = client(baseUrl)
    await session.login(account.loginId, password)
    return session
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      throw new Error(`The account ${account.loginId} exists with another password. Set the DEMO_PASSWORD that `
        + 'was used before. Nothing more was changed.')
    }
    throw error
  }
}

/** The project made earlier, seen by the demo PM; undefined when there is none. */
async function existingProject(password) {
  const pm = client(baseUrl)
  try {
    await pm.login(ACCOUNTS[0].loginId, password)
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return undefined
    throw error
  }
  const project = (await pm.get('/api/projects')).find((p) => p.name === PROJECT_NAME)
  return project && { pm, project }
}

async function report({ pm, project }, expected) {
  const requirements = await pm.get(`/api/projects/${project.id}/requirements`)
  const members = await pm.get(`/api/projects/${project.id}/members`)
  const lacking = ACCOUNTS
    .filter((a) => !members.some((m) => m.login_id === a.loginId && m.roles.includes(a.role)))
    .map((a) => `${a.loginId} as ${a.role}`)
  if (requirements.length < expected) lacking.push(`${expected - requirements.length} requirements`)
  console.log('The demo data is already there. Nothing was changed.')
  if (lacking.length > 0) {
    console.log(`It differs from the demo data. Missing: ${lacking.join(', ')}.`)
    console.log('If an earlier run stopped half-way, start again with an empty database.')
  }
}

async function main() {
  const password = demoPassword()
  const sample = JSON.parse(readFileSync(samplePath, 'utf8')).requirements
  await waitForApp(baseUrl)

  const found = await existingProject(password)
  if (found) {
    await report(found, sample.length)
    return
  }

  const sessions = []
  for (const account of ACCOUNTS) sessions.push(await signedUp(account, password))
  const pm = sessions[0]
  const project = await pm.post('/api/projects', {
    name: PROJECT_NAME,
    description: '架空の受発注システム刷新のデモ用プロジェクトです。',
  })
  for (const account of ACCOUNTS.slice(1)) {
    await pm.post(`/api/projects/${project.id}/members`, { login_id: account.loginId, role: account.role })
  }
  for (const requirement of sample) {
    await pm.post(`/api/projects/${project.id}/requirements`, requirement)
  }
  console.log(`Demo data loaded: ${ACCOUNTS.length} accounts, 1 project, ${sample.length} requirements.`)
  console.log(`Sign in as ${ACCOUNTS.map((a) => a.loginId).join(', ')} with DEMO_PASSWORD.`)
}

main().catch((error) => {
  console.error(error.message)
  process.exitCode = 1
})
