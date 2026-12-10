/** 장르 코드를 화면 표기로 (SLICE_OF_LIFE → SLICE OF LIFE) */
export const genreLabel = (code: string) => code.replaceAll('_', ' ')

/** 회차·컷 번호 두 자리 (1 → 01) */
export const pad = (n: number) => String(n).padStart(2, '0')
