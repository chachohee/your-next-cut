import { api } from './client'
import type { Genre, StorySummary } from './types'

export const fetchGenres = () => api<Genre[]>('/genres')

export const fetchStories = (genre?: string) =>
  api<StorySummary[]>(genre ? `/stories?genre=${encodeURIComponent(genre)}` : '/stories')
