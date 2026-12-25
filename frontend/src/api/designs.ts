import { request } from './client'
import type { Category } from './requirements'

export const ITEM_TYPES = ['SCR', 'API', 'DB', 'FLW'] as const

export type ItemType = (typeof ITEM_TYPES)[number]

export interface DesignItem {
  code: string
  type: ItemType
  title: string
  body: string
  requirement_codes: string[]
}

export interface Design {
  id: string
  project_id: string
  run_id: string
  model: string
  created_at: string
  current: boolean
  additional_instructions: string | null
  items: DesignItem[]
}

export interface TraceRow {
  requirement_code: string
  title: string
  category: Category
  mapped: boolean
  items: Pick<DesignItem, 'code' | 'type' | 'title'>[]
}

export interface DesignContent {
  design: Design
  traceability: TraceRow[]
}

const path = (id: string) => `/api/designs/${encodeURIComponent(id)}`

export const generateDesign = (projectId: string, additional_instructions: string) =>
  request<Design>('POST', `/api/projects/${encodeURIComponent(projectId)}/design-runs`, { additional_instructions })

export async function getDesignContent(id: string): Promise<DesignContent> {
  const [design, traceability] = await Promise.all([
    request<Design>('GET', path(id)),
    request<TraceRow[]>('GET', `${path(id)}/traceability`),
  ])
  return { design, traceability }
}
