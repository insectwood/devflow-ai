import { ITEM_TYPES, type DesignContent } from '../api/designs'
import { t } from '../messages'
import { formatDateTime, formatNumber } from '../messages/format'

/** DES-SCR-007: one design document and its traceability table, read-only (REQ-008, REQ-013). */
export default function DesignView({ content }: { content: DesignContent }) {
  const { design, traceability } = content
  const unmapped = traceability.filter((row) => !row.mapped).length

  return (
    <section>
      <p>
        {t('design.created_at')}: {formatDateTime(design.created_at)}
      </p>
      {design.model === 'fake' && <p role="note">{t('design.fake')}</p>}
      {design.additional_instructions && (
        <>
          <p>{t('design.instructions_used')}:</p>
          <p style={{ whiteSpace: 'pre-wrap' }}>{design.additional_instructions}</p>
        </>
      )}

      <h3>{t('design.traceability')}</h3>
      <p role="note">
        {unmapped > 0 ? (
          <strong>
            {t('design.unmapped_count')}: {formatNumber(unmapped)}
          </strong>
        ) : (
          t('design.all_mapped')
        )}
      </p>
      <table>
        <thead>
          <tr>
            <th>{t('design.requirement')}</th>
            <th>{t('requirement.category')}</th>
            <th>{t('design.items')}</th>
          </tr>
        </thead>
        <tbody>
          {traceability.map((row) => (
            <tr key={row.requirement_code}>
              <td>
                {row.requirement_code} {row.title}
              </td>
              <td>{t(`category.${row.category}`)}</td>
              <td>
                {row.mapped ? (
                  row.items.map((item) => (
                    <div key={item.code}>
                      {item.code} {item.title}
                    </div>
                  ))
                ) : (
                  <strong>{t('design.unmapped')}</strong>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {ITEM_TYPES.map((type) => {
        const items = design.items.filter((item) => item.type === type)
        if (items.length === 0) {
          return null
        }
        return (
          <section key={type}>
            <h3>{t(`item_type.${type}`)}</h3>
            {items.map((item) => (
              <article key={item.code}>
                <h4>
                  {item.code} {item.title}
                </h4>
                <p style={{ whiteSpace: 'pre-wrap' }}>{item.body}</p>
                <p>
                  {t('design.based_on')}: {item.requirement_codes.join(', ')}
                </p>
              </article>
            ))}
          </section>
        )
      })}
    </section>
  )
}
