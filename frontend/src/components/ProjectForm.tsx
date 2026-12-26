import { useState, type SubmitEvent } from 'react'
import { t } from '../messages'

interface Props {
  initialName?: string
  initialDescription?: string
  submitLabel: string
  disabled: boolean
  onSubmit: (name: string, description: string, reset: () => void) => void
}

export default function ProjectForm({ initialName = '', initialDescription = '', submitLabel, disabled, onSubmit }: Props) {
  const [name, setName] = useState(initialName)
  const [description, setDescription] = useState(initialDescription)

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    onSubmit(name, description, () => {
      setName('')
      setDescription('')
    })
  }

  return (
    <form onSubmit={submit}>
      <p>
        <label>
          {t('field.name')}
          <br />
          <input value={name} onChange={(e) => setName(e.target.value)} disabled={disabled} required />
        </label>
      </p>
      <p>
        <label>
          {t('field.description')}
          <br />
          <textarea value={description} onChange={(e) => setDescription(e.target.value)} disabled={disabled} rows={3} />
        </label>
      </p>
      <button type="submit" className="primary" disabled={disabled}>
        {submitLabel}
      </button>
    </form>
  )
}
