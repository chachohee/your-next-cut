---
name: deploy
description: dev를 main에 합치고 버전 태그를 올려 운영 서버에 배포한다. 배포 전 확인, 버전 번호 정하기, Actions 지켜보기, 운영 확인, 실패 시 되돌리기까지. 사용자가 /deploy로 부를 때만 쓴다.
disable-model-invocation: true
argument-hint: "[patch|minor|major] (생략하면 변경 내용을 보고 제안)"
---

# 운영 배포

근거 문서: `docs/03-implementation/deploy.md`("배포 흐름", "버전 올리기", "운영"), `docs/03-implementation/branch-strategy.md`.
태그(`v*.*.*`)가 올라가면 `.github/workflows/deploy.yml`이 이미지를 만들어 Lightsail 서버에서 교체한다. **main에 머지만 해서는 배포되지 않는다.**

## 지킬 것
- **머지와 태그는 사용자가 확인한 뒤에만.** 각 단계에서 무엇을 할지 보여 주고, 사용자가 "머지해", "배포해"라고 하기 전에는 `gh pr merge`, `gh release create`를 실행하지 않는다.
- 서버에 SSH로 들어가 명령을 실행하는 것(되돌리기 포함)은 명령을 보여 주고 사용자가 승인한 뒤에만.
- 운영 사이트에서 작품을 플레이하지 않는다(통계가 오염됨). 확인은 읽기 API와 화면 열림만.
- 비밀값(`.env`, 시크릿)은 읽거나 출력하지 않는다.
- PR 제목에 `@Immutable` 같은 어노테이션이 있으면 백틱으로 감싼다(릴리스 노트에서 GitHub 멘션이 됨).

## 1. 배포 전 확인
```bash
git fetch origin
gh pr list --base dev --state open           # dev에 아직 안 합친 PR
git log --oneline origin/main..origin/dev    # 이번에 나갈 커밋
gh release list --limit 1                    # 지금 운영 버전
gh run list --branch dev --limit 3           # dev CI가 초록인지
```
- 나갈 커밋이 없으면 멈추고 알린다.
- dev CI가 실패 중이면 멈춘다.
- 커밋 중 `src/main/resources/db/migration/`에 새 파일이 있으면 알린다. 컬럼·테이블을 지우거나 이름을 바꾸는 마이그레이션이면 되돌리기가 안 되므로 꼭 짚는다.
- 문서만 바뀌었으면(`docs/`, `README.md`, `*.md`만) 배포하지 않고 dev → main 머지만 한다. 태그를 올리지 않는다.

## 2. 버전 번호 정하기
지금 버전에서 하나 올린다. 인자가 있으면 그대로, 없으면 커밋을 보고 제안한다.
- **PATCH** (`v1.8.3`): 버그 수정, 문구·스타일
- **MINOR** (`v1.9.0`): 새 기능, 하위 호환되는 DB 마이그레이션
- **MAJOR** (`v2.0.0`): 데이터·URL 구조가 바뀌어 이전 버전으로 되돌릴 수 없을 때

## 3. dev → main PR
```bash
gh pr create --base main --head dev --title "릴리스 vX.Y.Z" --body "(나갈 PR 목록)"
gh pr checks <번호> --watch
```
CI가 모두 통과하면 PR 링크와 함께 머지할지 묻는다. "머지해"를 들은 뒤:
```bash
gh pr merge <번호> --merge
```

## 4. 태그 올리기 (= 배포 시작)
사용자가 배포를 확인하면:
```bash
gh release create vX.Y.Z --target main --generate-notes
```
MINOR·MAJOR면 그 버전 줄 브랜치도 만든다:
```bash
git fetch origin --tags
git push origin vX.Y.Z^{commit}:refs/heads/release/X.Y
```

## 5. 배포 지켜보기
```bash
gh run list --workflow deploy --limit 1
gh run watch <run-id> --exit-status
```
- 실패하면 `gh run view <run-id> --log-failed`로 원인을 보여 준다. "API가 3분 안에 뜨지 않음"이면 로그 끝의 api 컨테이너 로그(Flyway, 설정 오류)를 먼저 본다.

## 6. 운영 확인
```bash
curl -s -o /dev/null -w "%{http_code}\n" https://yournextcut.com/
curl -s -o /dev/null -w "%{http_code}\n" https://yournextcut.com/api/genres
```
- 둘 다 200이면 끝. 이번에 바뀐 화면이 있으면 사용자에게 직접 열어 확인해 달라고 한다(플레이는 하지 않음).
- 결과를 한 줄로 보고: 버전, 나간 PR, 확인 결과, 릴리스 링크.

## 7. 문제가 있으면 되돌리기
서버에는 최근 3개 버전 이미지가 남아 있다. 명령을 보여 주고 승인을 받은 뒤 실행한다.
```bash
ssh -i ~/.ssh/yournextcut_server ubuntu@<서버> \
  'cd ~/your-next-cut && docker images your-next-cut-api'
ssh -i ~/.ssh/yournextcut_server ubuntu@<서버> \
  'cd ~/your-next-cut && IMAGE_TAG=vX.Y.Z docker compose up -d && echo vX.Y.Z > current-tag'
```
- 더 오래된 버전: Actions → deploy → Run workflow에서 그 태그를 골라 다시 배포.
- DB 마이그레이션은 되돌아가지 않는다. 지우거나 이름을 바꾼 마이그레이션이 들어간 버전이면 백업 복원이 필요하다(deploy.md "운영 → 복원"). 사용자와 먼저 상의한다.
