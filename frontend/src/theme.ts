/** 화면 색은 작품의 대표 장르 테마를 따름 (CLAUDE.md). 테마가 따로 없는 장르는 base */
export type Theme = 'base' | 'romance' | 'mystery'

const THEMES: Record<string, Theme> = {
  ROMANCE: 'romance',
  MYSTERY: 'mystery',
}

export const themeOf = (genreCode: string): Theme => THEMES[genreCode] ?? 'base'
