import assert from 'node:assert/strict'
import { test } from 'node:test'
import { confirmKey, operationsFor } from '../src/logic/approval.ts'
import { groupFindings } from '../src/logic/findings.ts'
import { chosen, isChanged, toggle } from '../src/logic/selection.ts'
import { stampDate, stampName } from '../src/logic/stamp.ts'

test('TC-101 (REQ-007): the operations shown depend on the status', () => {
  assert.deepEqual(operationsFor('DRAFT'), ['SUBMIT'])
  assert.deepEqual(operationsFor('IN_REVIEW'), ['APPROVE', 'REJECT'])
  assert.deepEqual(operationsFor('APPROVED'), [])
})

test('TC-101 (REQ-007): a confirmation is compared with the content by value', () => {
  const requirement = () => ({
    id: 'r1',
    code: 'REQ-001',
    title: 'title',
    category: 'FUNCTIONAL',
    original_text: 'text',
    acceptance_conditions: ['a'],
  })
  const key = confirmKey(1, null, [requirement()])

  assert.equal(confirmKey(1, null, [requirement()]), key)
  assert.notEqual(confirmKey(2, null, [requirement()]), key)
  assert.notEqual(confirmKey(1, null, [{ ...requirement(), original_text: 'changed' }]), key)
  assert.notEqual(confirmKey(1, null, [{ ...requirement(), acceptance_conditions: [] }]), key)
  assert.notEqual(confirmKey(1, null, []), key)
  assert.notEqual(confirmKey(1, 'design-2', []), confirmKey(1, 'design-1', []))
})

test('TC-102 (REQ-007): the name in a stamp', () => {
  assert.deepEqual(stampName('田中 浩一'), { text: '田中', small: false })
  assert.deepEqual(stampName('佐々木\u3000健'), { text: '佐々木', small: true })
  assert.deepEqual(stampName('Christopher Lee'), { text: 'Chri', small: true })
  assert.deepEqual(stampName('勅使河原美咲'), { text: '勅使河原', small: true })
  assert.deepEqual(stampName('鈴木'), { text: '鈴木', small: false })
  assert.deepEqual(stampName('👨‍👩‍👧👍🏽あいうえ'), { text: '👨‍👩‍👧👍🏽あい', small: true })
})

test('TC-102 (REQ-007): the date in a stamp', () => {
  assert.equal(stampDate(new Date(2026, 0, 5, 12).toISOString()), '26.01.05')
})

test('TC-103 (REQ-005): findings are grouped by severity and the most severe group is open', () => {
  const finding = (severity, id) => ({ severity, id })
  const groups = groupFindings([finding('INFO', 1), finding('WARN', 2), finding('INFO', 3)])

  assert.deepEqual(
    groups.map((g) => [g.severity, g.findings.map((f) => f.id), g.open]),
    [
      ['WARN', [2], true],
      ['INFO', [1, 3], false],
    ],
  )
  assert.deepEqual(groupFindings([]), [])
})

test('TC-103 (REQ-005): an untouched selection follows the server, a touched one is kept', () => {
  const saved = [
    { id: 'a', adopted: true },
    { id: 'b', adopted: false },
  ]
  const changedByOthers = [
    { id: 'a', adopted: false },
    { id: 'b', adopted: true },
  ]
  assert.deepEqual([...chosen(changedByOthers, undefined)], ['b'])

  const draft = toggle(saved, undefined, 'b')
  assert.equal(isChanged(saved, draft), true)
  assert.deepEqual([...chosen(changedByOthers, draft)].sort(), ['a', 'b'])

  // Back to what is saved: no longer touched
  assert.equal(toggle(saved, draft, 'b'), undefined)
})
