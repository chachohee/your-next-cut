import { useOutletContext } from 'react-router'

export type AdminContext = { reloadSidebar: () => void }

/** 작품·장르를 만들거나 고친 화면이 왼쪽 목록을 다시 불러오게 함 */
export const useAdminContext = () => useOutletContext<AdminContext>()
