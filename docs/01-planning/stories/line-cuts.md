# 대사 컷 준비표 (1화 두 작품)

장면 하나에 그림이 1장이면 대사 7~10줄 동안 화면이 멈춰 있어서, 대사 줄마다 그림을 바꿀 수 있게 함 (v1.2.0, [api.md](../../02-design/api.md) 3.7·4.2). 이 문서는 **어느 대사에서 어떤 그림으로 바꿀지**와 새로 만들 그림의 프롬프트입니다. 대본은 [romance-01-script.md](romance-01-script.md), [mystery-01-script.md](mystery-01-script.md)

상태: 새 그림 37장 (로맨스 17, 미스터리 20) — [ ] 만들기 전

## 그림 만드는 법 (Gemini에 넣는 것)
표의 **프롬프트 칸에는 그 컷의 내용만** 있습니다. 그림 조건(세로 9:16, 1인칭, 글자 없음 등)은 아래 **공통 스타일**에 있으니, 매번 **공통 스타일 + 표의 프롬프트**를 이어 붙여 넣습니다.

```
Original Korean anime-style illustration, clean line art, soft cel shading, cinematic lighting,
vertical 9:16 composition, first-person point of view (the viewer is the protagonist and is not shown),
main subject and faces in the upper 60% of the frame, the lower 40% is a calm, darker background area,
no text, no letters, no logos, no watermark.
Original characters only; do not imitate any existing anime, studio style, or real person.
Keep the same art style, lighting, weather, and outfits as the attached scene image.
(여기에 표의 프롬프트)
```
(맨 아래 한 줄 "Keep the same…"은 이 문서에서 더한 것: 같은 장면 안의 컷이 이어지게)

**첨부할 그림** (프롬프트와 같이 올림)
1. **같은 장면의 원래 그림**: 장면 제목 옆 "원래 그림"에 적힌 그림. 예: S1 표의 컷이면 `romance01-S1.webp`, 엔딩 E2의 컷이면 `romance01-E2.webp`
2. **나오는 인물의 기준 그림**(image-prompts.md 1단계에서 만든 것): 로맨스는 하진, 미스터리는 프롬프트에 이름이 나온 인물만. "No people" 컷은 인물 기준 그림을 첨부하지 않음 (사람을 그려 넣음, image-prompts.md "만들어 보고 알게 된 것")

**표 읽는 법**
- **줄**: 대본 표에서 몇 번째 대사부터 이 그림으로 바꾸는지 (위에서부터 1, 2, 3…)
- **저장할 이름**: 다 만든 그림을 저장할 파일 이름 (`.webp`, 품질 85). 첨부할 그림이 아님
- **장면 그림으로 돌아감**: 새 그림을 만들지 않는 줄. 그 장면의 원래 그림으로 돌아감 (넣는 법 2번)

## 넣는 법 (관리자 에디터)
1. 장면을 열고, 대사 칸에서 **표의 "줄" 번째 대사에 커서를 둔 뒤 "대사에 그림 넣기"** → 저장한 그림을 고르면 그 줄 앞에 `[scenes/….webp]`가 들어감 → 저장
2. "장면 그림으로 돌아감" 줄: 에디터의 "미디어 key" 칸 값을 복사해 그 줄 앞에 `[그 key]`로 적음
3. 미리보기로 처음부터 넘겨 보고 확인 (공개한 회차도 그림은 바꿀 수 있음)

**우선순위 ★**: 모든 플레이어가 지나는 시작(S1)·합류(S3) 장면부터. 그다음 S2·S4, 엔딩 순서

---

## 로맨스 — 우산 하나 거리 (17장)

### S1. 비 오는 도서관 앞 ★ (7줄, 원래 그림 `romance01-S1.webp`: 출입문 앞 빈손의 하진)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 1 | 시험 기간 3주째. 도서관 3층 창가… | **romance01-S1-1** | Night, quiet university library 3rd floor window seat, Hajin sitting across the desk from the viewer, studying with headphones, desk lamp light, open books, dark window behind her, not looking at the viewer |
| 4 | 하진도 출입문 앞에 서 있다… | 장면 그림으로 돌아감 | — |
| 6 | 내 가방에는 접이식 우산이 하나… | **romance01-S1-6** | Close-up from first-person view, the viewer's hand (sleeve only) holding a small closed navy folding umbrella half pulled out of a bag, library glass doors and heavy rain blurred in the background, Hajin's silhouette blurred at the door |

### S2-A. 한 우산 아래 10분 (9줄, 원래 그림 `romance01-S2-A.webp`: 우산을 나눠 쓴 하진)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 2 | 어? 진짜요? …맨날 맞은편에… | **romance01-S2-A-2** | At the library entrance at night in the rain, Hajin turning toward the viewer in surprise, eyes wide, then a small embarrassed smile, pointing lightly at the viewer, warm light from the doors |
| 4 | 우산 하나 아래, 어깨 사이에 주먹 하나만큼의 틈… | **romance01-S2-A-4** | Close-up under one small umbrella at night, the narrow gap between Hajin's shoulder (cream cardigan) and the viewer's shoulder (sleeve only), rain drops falling from the umbrella edge into the gap, streetlight bokeh |
| 8 | 하진이 반 걸음 다가왔다… | **romance01-S2-A-8** | Under the umbrella, Hajin has stepped closer, her face very near, looking up at the viewer with a shy but brave smile, cheeks slightly pink, rain and streetlights behind |

### S2-B. 다음 날, 그 사람이 먼저 (6줄, 원래 그림 `romance01-S2-B.webp`: 창가 자리, 캔커피와 하진)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 1 | 못 본 척 우산을 펴고 먼저 나왔다… | **romance01-S2-B-1** | Night street in heavy rain, first-person view walking away under a small umbrella, looking down at wet pavement, the lit library entrance far behind reflected in puddles, lonely mood. No people visible |
| 2 | 다음 날, 3층 창가. 내 자리에 따뜻한 캔커피가… | **romance01-S2-B-2** | Daytime library window seat, close-up of a warm plain unlabeled canned coffee placed on the desk in front of the viewer, sunlight, open notebook. No people, no text on the can |
| 3 | 어제 먼저 가셨죠… | 장면 그림으로 돌아감 | — |

### S3. 처음으로 같이 카페에 간다 ★ (7줄, 원래 그림 `romance01-S3.webp`: 컵을 만지작거리며 아래를 보는 하진)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 4 | 저는 과 주점이요. …말 놓을래? | **romance01-S3-4** | Same cozy cafe by the rainy window, Hajin leaning forward on the table toward the viewer, playful teasing smile, one hand raised a little as if suggesting something |
| 5 | 대답을 고르는 사이, 하진이 컵을 만지작거린다… | 장면 그림으로 돌아감 | — |
| 6 | 사실 나, 맞은편 자리 일부러 앉은 거 알아? | **romance01-S3-6** | Same cafe, close-up of Hajin glancing up at the viewer from her coffee cup, eyes just above the cup rim, an unreadable half smile, rain drops on the window behind |

### S4-A. 분위기가 묘해진다 (8줄, 원래 그림 `romance01-S4-A.webp`: 진지하게 바라보는 하진)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 1 | …나도. 나도 일부러 앉았어. | **romance01-S4-A-1** | Same cafe, Hajin frozen mid-motion setting her cup down, surprised wide eyes looking straight at the viewer, steam rising from the cup |
| 6 | 둘 다 웃음이 터졌다… | **romance01-S4-A-6** | Same cafe, Hajin laughing with her eyes closed, covering her mouth with her hand, shoulders shaking, warm light |
| 7 | 그럼 우리, 지금 무슨 사이야? | 장면 그림으로 돌아감 | — |

### S4-B. 편한 사이가 된다 (7줄, 원래 그림 `romance01-S4-B.webp`: 식당에서 편하게 웃는 하진)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 4 | 일주일 사이, 우리는 매일 같이 저녁을… | **romance01-S4-B-4** | Evening campus street, Hajin walking beside the viewer holding a plain takeout bag, laughing and talking, streetlights turning on, casual friendly mood |
| 6 | 친구 중에. 그 말이 컵 바닥의 얼음처럼… | **romance01-S4-B-6** | Close-up of a glass of iced water on a restaurant table, a few melting ice cubes at the bottom, Hajin's hand and cardigan sleeve blurred in the background. Face not shown |
| 7 | 아 맞다, 너는 요즘 좋아하는 사람 없어? | 장면 그림으로 돌아감 | — |

### E1~E4 (엔딩)
원래 그림은 그 엔딩의 그림 (예: E2 컷이면 `작품-E2.webp`)
| 장면 · 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| E1 · 4 | …내 거 작은데. | **romance01-E1-4** | Outside the cafe at night, rain starting again, Hajin under the viewer's small open umbrella (the viewer's hand holding the handle, sleeve only), standing very close, looking up and grinning |
| E2 · 3 | 축제 날. 과 주점은 생각보다 바빴고… | **romance01-E2-3** | Festival night, crowded department pub booth with paper lanterns, Hajin in an apron carrying trays, busy and cheerful, not looking at the viewer, seen from a distance |
| E2 · 4 | 마감 무렵, 하진 옆에는 같은 과 선배가… | 장면 그림으로 돌아감 | — |
| E3 · 3 | 축제도 같이 갔고, 방학엔 서로의 고향에… | **romance01-E3-3** | Summer daytime train by the window, Hajin sitting beside the viewer asleep leaning against the window, green fields passing outside, plain snack bag on her lap |
| E3 · 5 | 그래도 지금, 하진은 내게 가장 먼저 전화하는… | 장면 그림으로 돌아감 | — |
| E4 · 6 | 그 사람 말고, 나 먼저 말할래… | **romance01-E4-6** | Same restaurant table, Hajin leaning forward with her face bright red, eyes squeezed shut, both hands gripping the cup, blurting out a confession |

---

## 미스터리 — 정전 3분 (20장)

### S1. 정전 3분, 사라진 노트북 ★ (10줄, 원래 그림 `mystery01-S1.webp`: 불이 켜진 뒤 빈 테이블을 보는 도현)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 1 | 영상 동아리 '컷'의 MT. 가평의 작은 펜션… | **mystery01-S1-1** | Exterior of a small wooden countryside pension at night in the rain, warm lit windows, a dark parked car in the yard, mountains in mist. No people, not photorealistic |
| 3 | 회장 도현 선배는 거실 테이블에 노트북을… | **mystery01-S1-3** | Bright pension living room, a plain closed silver laptop with no logo on a wooden table in the foreground, Dohyun (black-rimmed glasses, navy windbreaker over a grey hoodie) walking away toward the kitchen in the background |
| 4 | 그때였다. 탁, 하는 소리와 함께 모든 불이… | **mystery01-S1-4** | Total blackout in the pension living room, almost pitch black, only rain-lit window outlines, a few phone flashlight beams moving in the dark. No faces visible |
| 7 | 불이 들어왔다. 거실 테이블 위가 비어 있었다. | 장면 그림으로 돌아감 | — |
| 10 | 너 추리물 좋아하잖아. 좀 찾아 줘. | **mystery01-S1-10** | Dohyun (black-rimmed glasses, navy windbreaker over a grey hoodie) facing the viewer directly, tired serious eyes, one hand on the empty table, asking for help |

### S2-A. 소파 밑 젖은 발자국 (6줄, 원래 그림 `mystery01-S2-A.webp`: 소파 밑 발자국)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 1 | 거실을 천천히 둘러봤다… | **mystery01-S2-A-1** | Pension living room, first-person view sweeping with a phone flashlight held in the viewer's hand (sleeve only), the empty table, sofa and rainy window in the beam. No people |
| 3 | 젖은 발자국. 현관에서 소파 쪽으로… | 장면 그림으로 돌아감 | — |
| 5 | 밖에는 비가 온다. 그리고 이 펜션의 차단기는… | **mystery01-S2-A-5** | Pension front entrance at night, the door slightly open, rain outside, a grey electrical breaker box visible on the outside wall under the eaves, wet floor at the threshold. No people |

### S2-B. 위치가 바뀐 차 키 (6줄, 원래 그림 `mystery01-S2-B.webp`: 차단기 함 아래 차 키)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 1 | 우산을 쓰고 마당으로 나갔다… | **mystery01-S2-B-1** | Pension yard at night in heavy rain, first-person view under an umbrella edge, a dark parked car ahead, puddles reflecting the porch light. No people |
| 3 | 저녁 전에 태오 선배는 차 키를 신발장 위에… | **mystery01-S2-B-3** | Memory-like softer tone, the pension shoe cabinet top by the entrance in warm evening light, car keys on a brown leather keyring placed neatly on it. No people |
| 4 | 지금 그 차 키가 차단기 함 아래 바닥에… | 장면 그림으로 돌아감 | — |

### S3. 세 사람의 이야기 ★ (8줄, 원래 그림 `mystery01-S3.webp`: 소파의 세 사람과 뒤의 도현)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 3 | 나는 화장실. 불 꺼져서 문 더듬다가… | **mystery01-S3-3** | Minjae (short brown undercut, black zip-up fleece) sitting on the sofa, shrugging casually with a too-relaxed smile, looking slightly away from the viewer |
| 4 | 저는 소파에 있었어요! 무서워서… | **mystery01-S3-4** | Sua (straight bangs, mustard yellow oversized hoodie) sitting on the sofa, hands clasped tightly on her knees, answering quickly and nervously to the viewer |
| 5 | 난 주방에서 도현이랑 라면 물 올리고… | **mystery01-S3-5** | Taeo (slightly long wavy dark hair, beige trench coat) leaning back on the sofa with a calm easy smile, glancing back at Dohyun (black-rimmed glasses, navy windbreaker) who stands behind with arms crossed |
| 7 | 다들 그럴듯하다… | 장면 그림으로 돌아감 | — |

### S4-A. 정전 직전, 차단기 옆에 (8줄, 원래 그림 `mystery01-S4-A.webp`: 발을 뒤로 빼는 민재)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 3 | …정전 직전에 담배 피우러 잠깐 나갔었어. | **mystery01-S4-A-3** | Minjae (short brown undercut, black fleece) scratching the back of his head, half-guilty smile, pulling a plain unlabeled cigarette pack partly out of his fleece pocket |
| 6 | 화장실에 있었다던 말과 다르다… | **mystery01-S4-A-6** | Outside the pension entrance under the eaves at night, the grey breaker box on the wall, a single cigarette butt on the wet ground below it, rain falling beyond the eaves. No people |

### S4-B. 비밀번호를 아는 사람 (8줄, 원래 그림 `mystery01-S4-B.webp`: 손을 쥐고 옆을 흘끗 보는 수아)
| 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| 4 | ……0614요. 회장님 생일. | **mystery01-S4-B-4** | Sua (straight bangs, mustard yellow hoodie) looking down, almost whispering, shoulders shrunk, guilty expression, soft lamp light |
| 7 | 대신 자꾸 태오 선배 쪽을 본다. | **mystery01-S4-B-7** | Over-the-shoulder view: Taeo's back and beige trench coat blurred in the foreground, Sua (straight bangs, yellow hoodie) in the background glancing at him with worried eyes |

### E1~E4 (엔딩)
원래 그림은 그 엔딩의 그림 (예: E2 컷이면 `작품-E2.webp`)
| 장면 · 줄 | 대사 (앞부분) | 저장할 이름 | 프롬프트 (공통 스타일 뒤에 붙임) |
|---|---|---|---|
| E1 · 7 | 노트북은 찾았다. 그날 밤, 발표는 없었다. | **mystery01-E1-7** | Night in the rain, an open car trunk lit by a phone flashlight, a plain closed silver laptop with no logo inside, rain drops in the light beam. No people, not photorealistic |
| E2 · 4 | 다음 날 아침, 노트북은 태오 선배 차 트렁크에서… | E3 장면 그림 다시 씀 (E3의 미디어 key) | — |
| E2 · 5 | 수아는 그 뒤로 동아리방에 오지 않았다. | **mystery01-E2-5** | Empty small university club room in daylight, a camera tripod and old posters with no text, one empty chair with a folded mustard yellow hoodie left on it. No people |
| E3 · 1 | 수아, 비밀번호 알고 있었지. 너야. | **mystery01-E3-1** | Pension living room at night, Sua (straight bangs, yellow hoodie) standing and facing the viewer, teary but determined, fists clenched, cold blue light |
| E3 · 5 | 노트북은 다음 날 아침, 태오 선배 차 트렁크에서… | 장면 그림으로 돌아감 | — |
| E4 · 5 | 태오 선배가 졌다는 듯 웃었다. | **mystery01-E4-5** | Taeo (wavy dark hair, beige trench coat) smiling in defeat, raising both hands slightly, looking at the viewer, others blurred around him |
| E4 · 8 | …너 진짜. | **mystery01-E4-8** | Dohyun (black-rimmed glasses, navy windbreaker) looking at Taeo with wet eyes and a crooked smile, about to laugh and cry at once |
| E4 · 9 | 노트북은 태오 선배 차 트렁크에서 나왔다… | 장면 그림으로 돌아감 | — |
