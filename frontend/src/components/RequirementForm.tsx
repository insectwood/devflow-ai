import { useState, type SubmitEvent } from 'react'
import { CATEGORIES, type Category, type RequirementInput } from '../api/requirements'
import { t } from '../messages'

interface Props {
  initial?: RequirementInput
  submitLabel: string
  disabled: boolean
  onSubmit: (input: RequirementInput, reset: () => void) => void
}

const EMPTY: RequirementInput = { title: '', category: 'FUNCTIONAL', original_text: '' }

export default function RequirementForm({ initial = EMPTY, submitLabel, disabled, onSubmit }: Props) {
  const [input, setInput] = useState<RequirementInput>(initial)

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    onSubmit(input, () => setInput(EMPTY))
  }

  return (
    <form onSubmit={submit}>
      <p>
        <label>
          {t('requirement.title')}
          <br />
          <input
            value={input.title}
            onChange={(e) => setInput({ ...input, title: e.target.value })}
            disabled={disabled}
            required
          />
        </label>
      </p>
      <p>
        <label>
          {t('requirement.category')}
          <br />
          <select
            value={input.category}
            onChange={(e) => setInput({ ...input, category: e.target.value as Category })}
            disabled={disabled}
          >
            {CATEGORIES.map((category) => (
              <option key={category} value={category}>
                {t(`category.${category}`)}
              </option>
            ))}
          </select>
        </label>
      </p>
      <p>
        <label>
          {t('requirement.original_text')}
          <br />
          <textarea
            value={input.original_text}
            onChange={(e) => setInput({ ...input, original_text: e.target.value })}
            disabled={disabled}
            rows={5}
            cols={60}
            required
          />
        </label>
      </p>
      <button type="submit" className="primary" disabled={disabled}>
        {submitLabel}
      </button>
    </form>
  )
}
