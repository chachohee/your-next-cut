import { useOutletContext } from 'react-router'
import type { AdminMe, AdminPermission } from './types'

export type AdminContext = {
  me: AdminMe
  /** 작품·장르를 만들거나 고친 화면이 왼쪽 목록을 다시 불러오게 함 */
  reloadSidebar: () => void
  /** 비밀번호를 바꾼 뒤 내 정보(권한·변경 필요 여부)를 다시 읽음 */
  reloadMe: () => void
}

export const useAdminContext = () => useOutletContext<AdminContext>()

/**
 * 권한 없는 메뉴·버튼을 숨기거나 끄는 데만 씀. 막는 것은 서버 (SecurityConfig)
 */
export function useCan(permission: AdminPermission) {
  return useAdminContext().me.permissions.includes(permission)
}
