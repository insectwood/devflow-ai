import type { Requirement } from '../api/requirements'
import { t } from '../messages'

/** DES-SCR-006: the requirements under approval, read-only. */
export default function DeliverableContent({ requirements }: { requirements: Requirement[] }) {
  if (requirements.length === 0) {
    return <p>{t('requirement.none')}</p>
  }
  return requirements.map(({ id, code, title, category, original_text, acceptance_conditions }) => (
    <article key={id} className="card">
      <h3>
        {code} {title}
      </h3>
      <p>
        {t('requirement.category')}: {t(`category.${category}`)}
      </p>
      <p className="pre-wrap">{original_text}</p>
      <p>{t('requirement.acceptance_conditions')}:</p>
      {acceptance_conditions.length === 0 ? (
        <p>{t('requirement.not_set')}</p>
      ) : (
        <ul>
          {acceptance_conditions.map((condition, index) => (
            <li key={index}>{condition}</li>
          ))}
        </ul>
      )}
    </article>
  ))
}
