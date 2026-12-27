// TC-109 (NFR-006): response times of the main read APIs under the condition of the basic design
// (20 projects, 100 requirements). It writes data, so use it only on a throwaway stack that holds the demo
// data and nothing else, started with LLM_MODE=fake and an empty ANTHROPIC_API_KEY. See the test report.
import { ACCOUNTS, PROJECT_NAME, client, demoPassword, waitForApp } from './demo/client.mjs'

const baseUrl = process.env.BASE_URL ?? 'http://localhost:8080'
const PROJECTS = 20
const REQUIREMENTS = 100
const CALLS = 20
const LIMIT_MS = 1000

async function prepare(sessions) {
  const [pm, pmo, customer] = sessions
  const projects = await pm.get('/api/projects')
  const project = projects[0]
  if (projects.length !== 1 || project.name !== PROJECT_NAME
      || (await pm.get(`/api/projects/${project.id}/analysis-runs`)).length > 0) {
    throw new Error('This is not a fresh demo database. Nothing was changed.')
  }
  const id = project.id

  const analysis = await pm.post(`/api/projects/${id}/analysis-runs`)
  if (analysis.model !== 'fake') throw new Error('The analysis was not fake. Stopped.')
  const byRequirement = Map.groupBy(analysis.candidates, (c) => c.requirement_id)
  await pm.post(`/api/analysis-runs/${analysis.run_id}/adoptions`, {
    selections: [...byRequirement].map(([requirementId, candidates]) => ({
      requirement_id: requirementId,
      candidate_ids: candidates.map((c) => c.id),
    })),
  })

  const approve = async (deliverableId) => {
    let current = await pm.get(`/api/deliverables/${deliverableId}`)
    current = await pm.post(`/api/deliverables/${deliverableId}/submit`, { row_version: current.row_version })
    for (const session of [pm, pmo, customer]) {
      current = await session.post(`/api/deliverables/${deliverableId}/approve`,
        { row_version: current.row_version, comment: '' })
    }
  }
  const deliverables = await pm.get(`/api/projects/${id}/deliverables`)
  const idOf = (type) => deliverables.find((d) => d.type === type).id
  await approve(idOf('REQUIREMENTS'))
  const design = await pm.post(`/api/projects/${id}/design-runs`)
  await approve(idOf('BASIC_DESIGN'))

  // The other projects share what is left of the requirements
  const others = PROJECTS - 1
  const rest = REQUIREMENTS - (await pm.get(`/api/projects/${id}/requirements`)).length
  for (let i = 0; i < others; i++) {
    const other = await pm.post('/api/projects', { name: `測定用プロジェクト${i + 1}`, description: '' })
    const count = Math.floor(rest / others) + (i < rest % others ? 1 : 0)
    for (let j = 0; j < count; j++) {
      await pm.post(`/api/projects/${other.id}/requirements`,
        { title: `測定用要件${j + 1}`, category: 'FUNCTIONAL', original_text: '応答時間の測定に使う架空の要件です。' })
    }
  }

  const run = (await pm.get(`/api/projects/${id}/agent-runs`))[0]
  return {
    'GET /api/me': '/api/me',
    'GET /api/projects': '/api/projects',
    'GET /api/projects/{id}': `/api/projects/${id}`,
    'GET /api/projects/{id}/members': `/api/projects/${id}/members`,
    'GET /api/projects/{id}/approval-routes': `/api/projects/${id}/approval-routes`,
    'GET /api/projects/{id}/requirements': `/api/projects/${id}/requirements`,
    'GET /api/projects/{id}/analysis-runs': `/api/projects/${id}/analysis-runs`,
    'GET /api/analysis-runs/{runId}': `/api/analysis-runs/${analysis.run_id}`,
    'GET /api/projects/{id}/deliverables': `/api/projects/${id}/deliverables`,
    'GET /api/deliverables/{id}': `/api/deliverables/${idOf('REQUIREMENTS')}`,
    'GET /api/deliverables/{id}/approval-records': `/api/deliverables/${idOf('REQUIREMENTS')}/approval-records`,
    'GET /api/designs/{designId}': `/api/designs/${design.design_id ?? design.id}`,
    'GET /api/designs/{designId}/traceability': `/api/designs/${design.design_id ?? design.id}/traceability`,
    'GET /api/projects/{id}/agent-runs': `/api/projects/${id}/agent-runs`,
    'GET /api/agent-runs/{runId}': `/api/agent-runs/${run.run_id ?? run.id}`,
  }
}

async function main() {
  const password = demoPassword()
  await waitForApp(baseUrl)
  const sessions = []
  for (const account of ACCOUNTS.slice(0, 3)) {
    const session = client(baseUrl)
    await session.login(account.loginId, password)
    sessions.push(session)
  }
  const endpoints = await prepare(sessions)
  const pm = sessions[0]

  const projects = await pm.get('/api/projects')
  let requirements = 0
  for (const project of projects) requirements += (await pm.get(`/api/projects/${project.id}/requirements`)).length
  console.log(`Data: ${projects.length} projects, ${requirements} requirements. ${CALLS} calls per API.`)
  console.log('| API | p95 (ms) | max (ms) |')
  console.log('|---|---|---|')

  let slow = 0
  for (const [name, path] of Object.entries(endpoints)) {
    const times = []
    for (let i = 0; i < CALLS; i++) {
      const start = performance.now()
      await pm.get(path)
      times.push(performance.now() - start)
    }
    times.sort((a, b) => a - b)
    const p95 = times[Math.ceil(CALLS * 0.95) - 1]
    if (p95 >= LIMIT_MS) slow++
    console.log(`| ${name} | ${p95.toFixed(1)} | ${times[CALLS - 1].toFixed(1)} |`)
  }
  console.log(slow === 0 ? `PASS: every p95 is under ${LIMIT_MS} ms.` : `FAIL: ${slow} APIs have a p95 of ${LIMIT_MS} ms or more.`)
  if (slow > 0) process.exitCode = 1
}

main().catch((error) => {
  console.error(error.message)
  process.exitCode = 1
})
