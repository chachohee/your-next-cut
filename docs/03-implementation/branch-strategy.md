# 브랜치 전략

> 결정 근거: Notion T-11

```mermaid
gitGraph
    commit id: "docs 초안"
    branch dev
    checkout dev
    branch feature/story-api
    checkout feature/story-api
    commit id: "장면 조회 API"
    commit id: "테스트"
    checkout dev
    merge feature/story-api
    checkout main
    merge dev tag: "v1.0.0"
    branch release/1.0
    checkout release/1.0
    commit id: "hotfix" tag: "v1.0.1"
    checkout main
    merge release/1.0
    checkout dev
    merge release/1.0
```

| 브랜치 | 역할 | 만드는 곳 → 합치는 곳 |
|---|---|---|
| `main` | 최신 버전. 여기에 합친 뒤 버전 태그를 올리면 운영 배포 | — |
| `release/X.Y` | 그 버전 줄(`v1.0.x`)을 남기는 브랜치. 패치는 여기서 냄 | `vX.Y.0` 태그에서 만듦 |
| `dev` | 다음 배포를 모으는 통합 브랜치 | — |
| `feature/*` | 기능 개발 (예: `feature/story-api`) | dev → dev |
| `docs/*` | 문서 작업 | dev → dev |
| `fix/*` | 버그 수정 | dev → dev |
| `hotfix/*` | 운영 긴급 수정 | release/X.Y → release/X.Y, 그다음 main·dev에도 |

## 규칙
- 작업은 항상 `dev`에서 브랜치를 만들고, **PR로만** `dev`에 합칩니다. 혼자 하는 프로젝트여도 PR에 변경 이유를 남깁니다.
- 배포할 때 `dev` → `main` PR을 만들고, 합친 뒤 버전 태그를 올립니다. 태그가 올라가면 배포가 시작됩니다 ([deploy.md](deploy.md) "버전 올리기")
- **새 기능 버전**(`v1.1.0`, `v2.0.0`): main에서 태그 → 그 태그에서 `release/1.1` 브랜치를 만듦
  ```
  gh release create v1.1.0 --target main --generate-notes
  git push origin v1.1.0^{commit}:refs/heads/release/1.1
  ```
- **패치**(`v1.0.1`): `release/1.0`에서 `hotfix/*` → PR로 `release/1.0` → 그 브랜치에서 태그
  ```
  gh release create v1.0.1 --target release/1.0 --generate-notes
  ```
  고친 내용이 다음 버전에서 빠지지 않게 `release/1.0` → `main`, `release/1.0` → `dev` PR도 만듦
- `main`, `dev`는 **브랜치 보호 규칙**이 걸려 있습니다 (2026-12-13, 레포 공개 전환 뒤): 직접 push·강제 push·삭제 불가, PR로만 합침(승인 수 0, 혼자라서), 관리자도 예외 없음
- 저장소의 "머지 후 브랜치 자동 삭제"는 켜 둠: 머지한 `feature/*`·`docs/*`·`fix/*`는 GitHub가 지움. 보호된 `main`·`dev`는 dev → main PR을 머지해도 지워지지 않음. `release/*`는 PR의 출발 브랜치가 아니라 그대로 남음
- 버전 번호: 버그 수정은 PATCH, 새 기능은 MINOR, 되돌릴 수 없는 큰 변경은 MAJOR
- 커밋 메시지: `타입: 내용` (feat, fix, docs, refactor, test, chore)
