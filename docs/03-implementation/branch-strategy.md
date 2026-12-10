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
    merge dev tag: "v0.1.0"
```

| 브랜치 | 역할 | 만드는 곳 → 합치는 곳 |
|---|---|---|
| `main` | 배포된 버전. 여기에 합쳐지면 운영 배포 | — |
| `dev` | 다음 배포를 모으는 통합 브랜치 | — |
| `feature/*` | 기능 개발 (예: `feature/story-api`) | dev → dev |
| `docs/*` | 문서 작업 | dev → dev |
| `fix/*` | 버그 수정 | dev → dev |
| `hotfix/*` | 운영 긴급 수정 | main → main, dev 둘 다 |

## 규칙
- 작업은 항상 `dev`에서 브랜치를 만들고, **PR로만** `dev`에 합칩니다. 혼자 하는 프로젝트여도 PR에 변경 이유를 남깁니다.
- 배포할 때 `dev` → `main` PR을 만들고, 합친 뒤 버전 태그(`v0.1.0`)를 붙입니다.
- 커밋 메시지: `타입: 내용` (feat, fix, docs, refactor, test, chore)
