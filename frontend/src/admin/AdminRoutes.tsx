import { Route, Routes } from 'react-router'
import { AccountsPage } from './AccountsPage'
import { AdminLayout } from './AdminLayout'
import { AdminHome } from './AdminPlaceholders'
import { EpisodeEditorPage } from './graph/EpisodeEditorPage'
import { PreviewPage } from './graph/PreviewPage'
import { AuditLogsPage } from './AuditLogsPage'
import { GenresPage } from './GenresPage'
import { LoginPage } from './LoginPage'
import { MembersPage } from './MembersPage'
import { PasswordPage } from './PasswordPage'
import { PushPage } from './PushPage'
import { StoryEditRoute } from './StoryEditPage'
import { TwoFactorPage } from './TwoFactorPage'

/** /admin/* 화면. 사용자 화면과 따로 불러옴 (App.tsx의 lazy) */
export default function AdminRoutes() {
  return (
    <Routes>
      <Route path="login" element={<LoginPage />} />
      <Route element={<AdminLayout />}>
        <Route index element={<AdminHome />} />
        <Route path="stories/new" element={<StoryEditRoute />} />
        <Route path="stories/:storyId" element={<StoryEditRoute />} />
        <Route path="genres" element={<GenresPage />} />
        <Route path="members" element={<MembersPage />} />
        <Route path="push" element={<PushPage />} />
        <Route path="episodes/:episodeId" element={<EpisodeEditorPage />} />
        <Route path="episodes/:episodeId/preview" element={<PreviewPage />} />
        <Route path="password" element={<PasswordPage />} />
        <Route path="two-factor" element={<TwoFactorPage />} />
        <Route path="accounts" element={<AccountsPage />} />
        <Route path="audit-logs" element={<AuditLogsPage />} />
        <Route path="*" element={<p className="t-caption muted">없는 관리자 화면이에요.</p>} />
      </Route>
    </Routes>
  )
}
