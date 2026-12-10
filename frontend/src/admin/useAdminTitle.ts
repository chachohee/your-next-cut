import { usePageTitle } from '../hooks/usePageTitle'

/**
 * 관리자 화면의 탭 제목: "장르 관리 · 관리자 · 다음 컷은 네가".
 * 여러 탭을 열어 두고 작업할 때 구분되게 하고, 화면이 바뀌면 제목(h1)으로 포커스를 옮김 (compliance.md 15번)
 */
export function useAdminTitle(title: string | undefined) {
  usePageTitle(title === undefined ? undefined : title ? `${title} · 관리자` : '관리자')
}
