import { useEffect } from 'react'
import { useLocation } from 'react-router'

const SITE = '다음 컷은 네가'

// 마지막으로 포커스를 옮긴 주소. 처음 연 화면은 옮기지 않고(화면 낭독기는 처음부터 읽음),
// 같은 주소 안에서 제목만 바뀌는 경우(플레이 중 엔딩, ?genre= 필터)도 옮기지 않음.
// 개발 모드(StrictMode)는 effect를 두 번 실행하므로 "처음 한 번" 플래그 대신 주소를 비교함
let lastPath: string | null = null

/**
 * 화면마다 탭 제목을 바꾸고, 화면이 바뀌면 그 화면의 제목(h1)으로 포커스를 옮김.
 * 한 페이지 앱(SPA)은 주소가 바뀌어도 브라우저가 새 페이지로 알리지 않아, 키보드·화면 낭독기 사용자는
 * 화면이 바뀐 걸 모르고 포커스가 사라진 버튼(body)에 남음 (compliance.md 15번)
 *
 * @param title 화면 제목. 데이터를 불러오는 중이면 undefined(그동안은 바꾸지 않음), 홈은 ''
 */
export function usePageTitle(title: string | undefined) {
  const { pathname } = useLocation()

  useEffect(() => {
    if (title === undefined) return
    document.title = title ? `${title} · ${SITE}` : SITE

    const previous = lastPath
    lastPath = pathname
    if (previous === null || previous === pathname) return
    // 화면이 스스로 포커스를 정했으면(플레이 화면의 '다음으로' 버튼, 엔딩 제목 등) 그대로 둠
    if (document.activeElement && document.activeElement !== document.body) return
    const heading = document.querySelector<HTMLElement>('main h1, h1')
    if (!heading) return
    heading.tabIndex = -1
    heading.focus()
  }, [title, pathname])
}
