// 부하 테스트 시나리오: 릴스를 보고 들어온 사람 한 명이 끝까지 플레이 (docs/03-implementation/load-test.md)
// 프론트가 화면마다 부르는 API를 같은 순서로 부르고, 화면을 읽는 시간만큼 쉼
//   홈 → 작품 상세 → 시작 → (대사 읽기 → 선택 → 결과 보기 / 자동 진행) × n → 엔딩 → 도감, 30%는 한 번 더 플레이
//
// 실행 (레포 루트): k6 run loadtest/player.js            단계별로 사람 수를 늘림
//                  k6 run -e PROFILE=smoke loadtest/player.js   5명 3분 (스크립트 점검)
// 환경 변수: BASE(기본 http://localhost:18080/api), THINK(쉬는 시간 배율, 기본 1), PROFILE(step|smoke)
import http from 'k6/http'
import { check, sleep } from 'k6'
import { Counter } from 'k6/metrics'

const BASE = __ENV.BASE || 'http://localhost:18080/api'
const THINK = Number(__ENV.THINK || 1)

const PROFILES = {
  // 한 번 플레이(대사·선택·결과 읽는 시간 포함)가 1~2분이라 엔딩·도감까지 닿게 3분
  smoke: [{ duration: '10s', target: 5 }, { duration: '3m', target: 5 }],
  // 동시에 플레이 중인 사람 수를 단계별로 늘리고 각 단계에서 2분 유지. 어느 단계에서 느려지기 시작하는지 봄
  step: [
    { duration: '30s', target: 50 }, { duration: '2m', target: 50 },
    { duration: '30s', target: 100 }, { duration: '2m', target: 100 },
    { duration: '30s', target: 200 }, { duration: '2m', target: 200 },
    { duration: '30s', target: 400 }, { duration: '2m', target: 400 },
    { duration: '30s', target: 0 },
  ],
}

export const options = {
  scenarios: {
    players: { executor: 'ramping-vus', startVUs: 0, stages: PROFILES[__ENV.PROFILE || 'step'], gracefulRampDown: '30s' },
  },
  // 목표 수치는 정하지 않음 ([ ]). 결과 표에 쓸 백분위만 지정
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
  // k6는 기준(threshold)이 걸린 요청 종류만 따로 집계하므로, 항상 통과하는 기준을 걸어 요청 종류별 시간을 남김
  thresholds: Object.fromEntries(
    [
      'POST /visitors', 'POST /events', 'GET /genres', 'GET /stories', 'GET /stories/{id}',
      'GET /episodes/{id}/sessions/current', 'POST /episodes/{id}/sessions', 'POST /sessions/{id}/choices',
      'POST /sessions/{id}/advance', 'GET /me/endings',
    ].map((name) => [`http_req_duration{name:${name}}`, ['max>=0']]),
  ),
}

const finished = new Counter('plays_finished')
const conflicts = new Counter('choice_conflicts') // 409 CONCURRENT_CHOICE (정상 동작이지만 세어 둠)

const think = (seconds) => sleep(seconds * THINK * (0.7 + Math.random() * 0.6))

function req(method, path, name, body, visitorId) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (visitorId) headers['X-Visitor-Id'] = visitorId
  return http.request(method, `${BASE}${path}`, body === undefined ? null : JSON.stringify(body), { headers, tags: { name } })
}

function ok(res, name, status = 200) {
  return check(res, { [`${name} ${status}`]: (r) => r.status === status })
}

/** 대사를 다 읽는 시간: 한 줄에 약 1.5초 */
const readDialogue = (scene) => think(Math.max(1, scene.dialogue.length * 1.5))

function playOnce(visitorId, storyId, episodeId) {
  let res = req('POST', `/episodes/${episodeId}/sessions`, 'POST /episodes/{id}/sessions', {}, visitorId)
  if (!ok(res, 'start', 201)) return
  const play = res.json()
  const sessionId = play.sessionId
  let scene = play.scene

  for (let step = 0; step < 20 && !scene.ending; step++) {
    readDialogue(scene)
    if (scene.choices.length > 0) {
      const choice = scene.choices[Math.floor(Math.random() * scene.choices.length)]
      think(2) // 선택지 고르기
      res = req('POST', `/sessions/${sessionId}/choices`, 'POST /sessions/{id}/choices', { choiceId: choice.id }, visitorId)
      if (res.status === 409) conflicts.add(1)
      if (!ok(res, 'choose')) return
      scene = res.json().nextScene
      think(3) // 선택 비율 보기
    } else {
      res = req('POST', `/sessions/${sessionId}/advance`, 'POST /sessions/{id}/advance', {}, visitorId)
      if (!ok(res, 'advance')) return
      scene = res.json().scene
    }
  }
  if (!scene.ending) return
  readDialogue(scene)
  finished.add(1)
  ok(req('GET', `/me/endings?storyId=${storyId}`, 'GET /me/endings', undefined, visitorId), 'endings')
  think(3)
}

export default function () {
  // 홈: 방문자 발급(처음 온 사람) → 방문 이벤트 → 장르·작품 목록
  let res = req('POST', '/visitors', 'POST /visitors', { utmSource: 'instagram', utmMedium: 'reel', utmCampaign: 'loadtest' })
  if (!ok(res, 'visitor', 201)) return
  const visitorId = res.json().visitorId
  ok(req('POST', '/events', 'POST /events', { type: 'VISIT', utmSource: 'instagram', path: '/' }, visitorId), 'visit', 204)
  ok(req('GET', '/genres', 'GET /genres'), 'genres')
  res = req('GET', '/stories', 'GET /stories')
  if (!ok(res, 'stories')) return
  const stories = res.json()
  think(3)

  // 작품 상세: 상세(내 엔딩 수 포함) + 이어보기 확인
  const storyId = stories[Math.floor(Math.random() * stories.length)].id
  res = req('GET', `/stories/${storyId}`, 'GET /stories/{id}', undefined, visitorId)
  if (!ok(res, 'detail')) return
  const episodeId = res.json().episodes[0].id
  ok(req('GET', `/episodes/${episodeId}/sessions/current`, 'GET /episodes/{id}/sessions/current', undefined, visitorId), 'current', 204)
  think(4)

  playOnce(visitorId, storyId, episodeId)
  if (Math.random() < 0.3) playOnce(visitorId, storyId, episodeId) // 다른 엔딩 보러 한 번 더
}

export function handleSummary(data) {
  // run.sh가 넘긴 실행 시각(STAMP)으로 같은 실행의 다른 결과 파일과 이름을 맞춤
  const file = `loadtest/results/${__ENV.PROFILE || 'step'}-${__ENV.STAMP || 'manual'}-k6.json`
  return { [file]: JSON.stringify(data, null, 1), stdout: textSummary(data) }
}

/** 요청 종류별 p50·p95·p99와 실패율만 간단히 */
function textSummary(data) {
  const rows = []
  for (const [key, m] of Object.entries(data.metrics)) {
    const name = key.match(/^http_req_duration\{name:(.+)\}$/)?.[1]
    if (name && m.values.count !== 0) {
      const v = m.values
      rows.push(`${name.padEnd(38)} p50 ${v['p(50)'].toFixed(1).padStart(7)}ms  p95 ${v['p(95)'].toFixed(1).padStart(7)}ms  p99 ${v['p(99)'].toFixed(1).padStart(7)}ms`)
    }
  }
  const all = data.metrics.http_req_duration.values
  const failed = data.metrics.http_req_failed.values.rate
  return [
    '',
    `전체 요청 ${data.metrics.http_reqs.values.count}건, 초당 ${data.metrics.http_reqs.values.rate.toFixed(1)}건, 실패율 ${(failed * 100).toFixed(2)}%`,
    `전체 p50 ${all['p(50)'].toFixed(1)}ms  p95 ${all['p(95)'].toFixed(1)}ms  p99 ${all['p(99)'].toFixed(1)}ms  max ${all.max.toFixed(1)}ms`,
    `끝까지 플레이 ${data.metrics.plays_finished?.values.count ?? 0}번, 동시 선택 409 ${data.metrics.choice_conflicts?.values.count ?? 0}번`,
    ...rows.sort(),
    '',
  ].join('\n')
}
