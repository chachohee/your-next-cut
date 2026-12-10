# 장면 이미지 준비표 (1차 두 작품)

도구: Google Gemini 앱 (나노바나나 2, 무료로 시작 — compliance.md 19번). 대본은 [romance-01-script.md](romance-01-script.md), [mystery-01-script.md](mystery-01-script.md)

장면 안에서 대사 줄마다 바꾸는 그림(v1.2.0)은 [line-cuts.md](line-cuts.md)

## 만드는 순서
1. **캐릭터 기준 그림**을 인물마다 1장씩 만듦 (정면·전신, 흰 배경). 마음에 들 때까지 다시 만들고 저장
2. 장면마다 **기준 그림을 같이 첨부**하고 아래 공통 스타일 + 장면 프롬프트를 넣음 → 얼굴·머리·옷이 유지됨
3. 고른 그림을 `작품코드-장면코드.png`(예: `romance01-S2-A.png`)로 저장 → 관리자 화면에서 장면마다 올림
4. 그림이 바뀌면 이 문서의 프롬프트도 고쳐서 남김 (다음 회차에서 같은 인물을 다시 그릴 때 씀)

상태: 1화 두 작품 기준 그림 5장 + 장면 22장 완료 (2026-12-07). 그림 파일은 레포에 넣지 않음. 원본 PNG는 따로 보관하고, **WebP(품질 85)로 바꿔서** 관리자 화면으로 올림 (`cwebp -q 85`, compliance.md 19번)

## 만들어 보고 알게 된 것 (2026-12-07)
- **여러 명이 나오면 사람과 역할이 뒤바뀜** (미스터리 S3·E1): 이름만 쓰지 않고 생김새를 같이 적음 (아래 장면 표에 반영)
- **사람이 없는 장면은 실사로 흐르거나 위아래 두 컷으로 나뉨** (미스터리 E3): "한 장면, 칸 나누지 않기"·"실사 아님"을 적고, 같은 작품의 다른 장면 그림을 그림체 참고로 첨부
- **단서용으로 첨부한 기준 그림은 사람까지 그려 넣음** (미스터리 S2-A·S2-B): "사람 없이 발자국·열쇠만"을 적음
- **실제 상품처럼 보이는 글자·로고가 생김** (로맨스 E3 컵라면, 미스터리 E3 노트북): "글자·로고 없는 무늬 없는 물건"으로 적음

## 화면 조건
- **세로 9:16** (플레이 화면 전체, 릴스와 같은 비율). Gemini에 "vertical 9:16"을 꼭 넣음
- **아래쪽 40%는 대사 카드가 덮음** → 인물 얼굴·중요한 물건은 위쪽 60% 안에
- **1인칭**: 플레이어는 화면에 나오지 않음. 상대가 카메라(플레이어)를 보는 구도. 손이 필요한 장면만 손을 넣음 (성별이 드러나지 않게 소매만)
- 글자·로고·워터마크 없음 (그림 속 간판·화면 글자도 없게)
- 단, Gemini 앱이 오른쪽 아래에 붙이는 ✦ 마크는 한국에서 끌 수 없어 그대로 둠. 플레이 화면에서는 대사 카드가, 릴스에서는 자막 띠가 가림 (compliance.md 19번)

## 공통 스타일 (모든 프롬프트 앞에 붙임)
```
Original Korean anime-style illustration, clean line art, soft cel shading, cinematic lighting,
vertical 9:16 composition, first-person point of view (the viewer is the protagonist and is not shown),
main subject and faces in the upper 60% of the frame, the lower 40% is a calm, darker background area,
no text, no letters, no logos, no watermark.
Original characters only; do not imitate any existing anime, studio style, or real person.
```
- 다른 작품·작가·스튜디오 이름을 프롬프트에 넣지 않음 (CLAUDE.md 콘텐츠 규칙)

---

## 로맨스 — 우산 하나 거리
톤: 비 오는 밤의 파란빛 + 카페·가로등의 따뜻한 주황빛. 테마 색(로맨스)과 맞게 차분한 분홍기

### 캐릭터 기준 그림
하진: **여성** (2026-12-07 결정). 플레이어 성별은 정하지 않음
```
Character reference sheet, full body front view and face close-up, plain white background.
Hajin, a 21-year-old Korean female university student, soft slightly messy dark brown hair,
gentle eyes, wearing an oversized cream knit cardigan over a white t-shirt, dark jeans, white sneakers,
a canvas tote bag with a small keychain name tag.
```

### 장면
| 장면 | 프롬프트 (공통 스타일 + 하진 기준 그림 첨부) |
|---|---|
| 표지 | Hajin standing under a library entrance awning at night, heavy rain, looking out at the rain with empty hands, warm light from the doors behind, title space at the top |
| S1 | Night, university library glass entrance, heavy rain outside, Hajin standing at the door with empty hands, looking up at the rain with a sigh, reflections on the wet floor |
| S2-A | Night street in the rain, sharing one small folding umbrella, Hajin very close beside the viewer, shoulder almost touching, slightly shy smile, rain drops falling at the umbrella edge, streetlights |
| S2-B | Daytime library window seat, a warm canned coffee placed on the desk in front of the viewer, Hajin sitting across the desk resting chin on hand, a little smile |
| S3 | Small cozy cafe by a window, light rain outside, Hajin sitting across the table playing with a coffee cup, looking down, not at the viewer |
| S4-A | Same cafe, the rain has stopped outside, Hajin looking straight at the viewer with a serious, slightly flushed face, cup set down |
| S4-B | Casual campus-front restaurant at evening, Hajin laughing comfortably across the table with ramen bowls |
| E1 | Cafe window, rain starting again, Hajin pointing at the window and smiling playfully at the viewer |
| E2 | Festival night, a crowded department pub booth with paper lanterns, Hajin far away in an apron laughing while cleaning up next to an upperclassman, seen from the entrance, bittersweet |
| E3 | Summer seaside breakwater, Hajin sitting beside the viewer eating cup noodles, relaxed friendly smile, sunset. The cup noodles are in plain, unlabeled, solid-color paper cups with no text, characters, or brand designs |
| E4 | Restaurant table, Hajin looking straight at the viewer with a stiff, determined, blushing face, gripping a cup tightly |

---

## 미스터리 — 정전 3분
톤: 비 오는 밤 펜션, 어두운 실내 + 휴대폰 불빛. 테마 색(미스터리)과 맞게 차가운 남색

### 캐릭터 기준 그림
각 인물 1장씩. 성별은 이름과 대본에서 정해짐 (수아 여성, 도현·민재·태오 남성) — 바꾸려면 대본의 호칭도 같이 확인
```
Character reference sheet, full body front view and face close-up, plain white background.
```
| 인물 | 뒤에 붙일 설명 |
|---|---|
| 도현 | Dohyun, 23-year-old Korean male university senior, club president, neat short black hair, black-rimmed glasses, navy windbreaker over a grey hoodie, serious and tired eyes |
| 민재 | Minjae, 22-year-old Korean male, club treasurer, short brown hair with an undercut, black zip-up fleece, cargo pants, white running sneakers with a distinct sole pattern |
| 수아 | Sua, 20-year-old Korean female freshman, shoulder-length black hair with bangs, oversized yellow hoodie, nervous habit of clasping hands |
| 태오 | Taeo, 23-year-old Korean male, calm smile, slightly long wavy hair, beige trench coat, holding car keys on a leather keyring |

### 장면
| 장면 | 프롬프트 (공통 스타일 + 등장인물 기준 그림 첨부) |
|---|---|
| 표지 | Dark pension living room during a blackout, an empty table lit by several phone flashlights, silhouettes of four people, rain on the window, title space at the top |
| S1 | Rainy night pension living room just after the lights come back, Dohyun staring at an empty wooden table in shock, others blurred in the background |
| S2-A | (민재 기준 그림은 밑창 무늬 참고용) Close low angle under a sofa lit by a phone flashlight, wet sneaker footprints with a clear zigzag sole pattern leading from the front door. No people in the scene, only the footprints |
| S2-B | (태오 기준 그림은 열쇠고리 참고용) Outside the pension in the rain at night, an open electrical breaker box on the wall, wet car keys on a brown leather keyring lying on the ground below, a dark parked car in the background. No people in the scene, only the keys |
| S3 | Pension living room, tense mood. Sitting on the sofa facing the viewer, left to right: Minjae (short brown undercut, black fleece), Sua (straight bangs, mustard yellow hoodie), Taeo (wavy dark hair, beige trench coat), Taeo sits casually and does not stand out. Dohyun (black-rimmed glasses, navy windbreaker over a grey hoodie) stands behind the sofa with arms crossed |
| S4-A | Minjae standing, pulling one foot back to hide wet sneaker toes, avoiding eye contact, phone light from below |
| S4-B | Sua sitting with hands clasped on her knees, glancing sideways toward someone off-frame, nervous |
| E1 | Quiet heavy mood, rain on the window. Minjae (short brown undercut, black fleece) stands with his head bowed low; Dohyun (black-rimmed glasses, navy windbreaker) stands beside him with arms crossed, watching silently. Minjae is the one bowing, not Dohyun |
| E2 | Sua holding back tears as everyone stares at her, cold blue lighting |
| E3 | (S2-B 그림을 그림체·차 참고로 첨부, 인물 기준 그림 없음) Not photorealistic, a single continuous scene, not split into panels. Next morning at the same pension, the same dark car with its trunk open, a plain closed silver laptop with no logo inside, wet gravel, grey misty morning light |
| E4 | Late night, Dohyun, Minjae, Sua, and Taeo seen from slightly behind sitting on the living room floor watching old club videos on the laptop, warm screen glow, rain stopped |
