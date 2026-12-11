# 장면 이미지 준비표 (2차 두 작품)

대본은 [comedy-01-script.md](comedy-01-script.md), [mystery-02-script.md](mystery-02-script.md). 1차 작품은 [image-prompts.md](image-prompts.md), [line-cuts.md](line-cuts.md)

도구: **Gemini API** (모델 `gemini-3.1-flash-image`, 1K, 9:16, 한 장 약 100원). 앱 대신 API로 스크립트가 프롬프트·첨부를 그대로 보내서 같은 조건으로 다시 만들 수 있음. 스크립트와 그림 원본은 레포 밖 그림 폴더에 둠 (`refs2.py` 인물 기준 그림, `scenes2.py` 장면, `lines2.py` 대사 컷)

상태: 인물 기준 그림 7장 + 장면 20장 + 대사 컷 19장 완료, 운영에 공개·반영 (2026-12-11)

## 그림체 (1차와 다르게)
1차 두 작품은 매끈한 애니풍이라 AI 기본 그림처럼 보인다는 피드백 → 장르마다 다른 그림체. 같은 장면을 4가지로 시험해 보고 고름 (2026-12-10)

| 작품 | 그림체 | 고른 이유 |
|---|---|---|
| 코미디 | 개그 만화 컬러: 거칠고 굵은 선, 과장된 얼굴, 집중선, 싸구려 인쇄 같은 납작한 색 | 과장된 표정이 밈 장면과 맞음. 미스터리와 홈 화면에서 한눈에 구분 |
| 미스터리 | 흑백 망가: 거친 펜선, 스크린톤, 강한 그림자 | 기괴한 분위기. 색이 없어 단서(개수·모양)가 또렷함 |

특정 작품·작가 이름은 프롬프트에 넣지 않고 **느낌만** 적음 ("Do not imitate any specific existing manga or artist", CLAUDE.md 콘텐츠 규칙)

### 공통 스타일
코미디
```
Original Japanese gag-manga style in color: crude, deliberately rough thick ink lines, exaggerated rubbery expressive face, flat slightly garish cheap print colors like a weekly comic magazine color page, no soft gradients, not glossy. Do not imitate any specific existing manga or artist.
```
미스터리
```
Original black and white Japanese manga style: rough ink pen lines, heavy black shadows, screentone dot shading, hatching, eerie horror-mystery mood, one single image, no panels. Not glossy, not 3D. Do not imitate any specific existing manga or artist.
```
모든 장면·대사 컷 공통 (스타일 뒤에 붙임)
```
Vertical 9:16, one single image, no panels, no split frames. First-person point of view: the viewer is the protagonist and is not shown (only a hand with a plain sleeve when needed). Main subject and faces in the upper 60% of the frame, the lower 40% calmer and darker. No text, no letters, no numbers, no speech bubbles, no sound effects, no logos, no watermark. Keep each attached character's face, hair and outfit exactly the same as in their reference sheet. Full-bleed single illustration filling the whole frame: absolutely no comic panel borders, no second panel, no inset. No katakana, no onomatopoeia, no signs, posters or captions with writing.
```

## 인물 기준 그림
앞에 공통으로 붙임
```
Character reference sheet: one character, full body front view standing, neutral pose, plain white background, vertical 9:16, no text, no letters, no logos, no watermark. Korean university student setting, original character.
```
| 이름 | 설명 |
|---|---|
| `comedy01-ref-taepung` | Taepung: Korean university student, early 20s, spiky messy black hair sticking up, smug grin with one tooth showing, thin eyebrows, wearing a bright green hoodie, grey jogger pants, white sneakers, a backpack on one shoulder; cocky troublemaker vibe |
| `comedy01-ref-boram` | Boram: Korean university student, early 20s, round face, round glasses, neat bob haircut, worried eyebrows, sweat drop, beige knit sweater over a collared shirt, holding a thick textbook to the chest; timid and anxious vibe |
| `comedy01-ref-librarian` | Librarian: Korean woman in her 40s, hair tied in a tight bun, thin rectangular glasses, completely expressionless deadpan face, navy cardigan over a white blouse, ID lanyard, long skirt; intimidating calm vibe |
| `mystery02-ref-jia` | Jia: Korean university student woman, early 20s, long straight black hair tied in a low ponytail, sharp guarded eyes, black padded jacket over a grey hoodie, track pants, slippers; protective and secretive vibe |
| `mystery02-ref-minho` | Minho: Korean university student man, early 20s, messy medium hair with a headband pushing it back, excitable wide eyes, oversized white t-shirt with no print, shorts, holding a smartphone recording; gossip and ghost-story vlogger vibe |
| `mystery02-ref-hangyeol` | Hangyeol: dormitory floor assistant, Korean man in his mid 20s, short tidy hair, tired calm eyes, dark circles, plain dark windbreaker with an ID card on a lanyard, holding a flashlight; responsible senior vibe |
| `mystery02-ref-seoyun` | Seoyun: Korean university student woman, early 20s, short wavy hair, gentle tired face, oversized dark hoodie with the hood down, jeans, holding a small pet carrier; quiet and kind vibe |

## 장면
장면마다 그 장면에 나오는 인물의 기준 그림을 첨부 (`인물` 칸)

| 장면 | 인물 | 프롬프트 |
|---|---|---|
| `comedy01-S1` | boram | Morning in exam season, in front of the glass doors of a university library reading room. The viewer's hand (plain grey sleeve) taps a student ID card on a turnstile reader that glows green. Boram stands beside, looking worried with a sweat drop. Through the glass, a packed, dead-silent reading room full of studying students. |
| `comedy01-S2-A` | boram | Inside a huge silent library reading room. Two hundred students all turn their heads toward the viewer at the same moment with shocked bulging eyes, one pen flying out of a hand. Boram at the side hides her face behind her textbook in embarrassment. Impact lines radiate from the viewer's position. |
| `comedy01-S2-B` | boram, librarian | First-person peeking out from behind a tall bookshelf like a spy movie. Boram crouches right behind, whispering nervously. Far away at the circulation desk, the expressionless librarian's gaze sweeps the room like a searchlight. In the far distance, a window seat with someone sitting in it, back turned. |
| `comedy01-S3` | taepung | Taepung sits in the window seat by a big bright window, his swivel chair turned toward the viewer. He presses a thumb-and-index-finger L shape to his forehead with an extremely smug, taunting grin. Speed lines behind him. Students around him slowly raise their phones to film. The whole frame is this one moment. |
| `comedy01-S4-A` | taepung, boram | A library aisle turned into a dance stage. Taepung bounces his shoulders in a taunting dance, pointing at the viewer. Students form a circle around, filming with phones, some clapping. Boram in the background clutches her head in despair. |
| `comedy01-S4-B` | librarian, taepung | Behind the circulation desk, the librarian slowly rises and pushes up her glasses with one finger, totally deadpan, dramatic dark aura and wavy lines around her (lines only, no writing). In the background Taepung freezes mid-dance, turning pale. |
| `comedy01-E1` | boram, librarian | Exactly the same composition as before: glass doors of the library reading room, the viewer's hand (plain grey sleeve) taps a student ID on the turnstile reader glowing green. Boram beside facepalms in disbelief. Inside, the librarian is already watching from the desk. |
| `comedy01-E2` | taepung | Outside the library on sunny stone stairs, selfie angle. Taepung grins making an L shape on his forehead; in the foreground the viewer's hand (plain grey sleeve) also makes an L shape. Both look like a goofy duo. Bright cheerful colors. The whole frame is this one selfie moment, no second panel. |
| `comedy01-E3` | taepung, boram | A corridor bench outside the reading room. Taepung sits slumped and defeated, holding a blank sheet of paper. Boram stands beside him with a resigned, empty stare, holding her textbook. Gloomy comedic rain cloud above them. Plain bare walls and a plain door with no posters, no signs, no plates. |
| `comedy01-E4` | librarian | Night, an empty library reading room lit by one desk lamp. Behind the desk, the librarian alone, with a completely deadpan face, presses a perfect L shape to her forehead, caught in the act, looking straight at the viewer. |
| `mystery02-S1` | hangyeol | Early morning, the end of a dormitory corridor. A dorm room door whose gaps are sealed on all four edges with grey duct tape stuck on the corridor-side face of the door and frame. A small blank paper note taped on the door. At the bottom edge, a few white cat hairs poke out from between the tape. Hangyeol stands at the door knocking, uneasy. Eerie, quiet. |
| `mystery02-S2-A` | jia | We are looking at a security camera monitor screen in a dark office: the screen shows a grainy black and white elevator interior seen from a high ceiling corner. Exactly four adult university students (no children, no white coats) seen from above and behind, faces not visible, facing the doors. Jia (low ponytail, black padded jacket) clearly holds TWO closed wet umbrellas, one in each hand, standing right in front of the back corner. In the mirror on the side wall, the reflection shows a fifth person in a deep hood standing in that corner facing the wall, the belly of the hoodie strangely bulging. CRT scanlines, eerie. |
| `mystery02-S2-B` | — | Dormitory 4th floor elevator hall at dawn, seen from a low crouching eye level so the umbrella stand fills the UPPER HALF of the frame (the umbrella handles near the top third, nothing important in the lower 40%). In the foreground a simple umbrella stand holding exactly 5 (five) long wet umbrellas standing apart from each other in one row so they can be counted, not 4, not 6, rain water pooling, no hands; one umbrella handle has a small cat-shaped charm. Between the umbrellas, down the corridor, the end door with its gaps sealed along all four edges by grey tape (no X shape). Moving boxes wrapped with the same grey tape in front of the neighboring door. No people. No signs or floor numbers. |
| `mystery02-S3` | jia, minho, hangyeol | The corridor in front of the dorm door whose gaps are sealed along all four edges with grey tape (tape runs along the edges only, no X shape, no writing on the tape). Jia stands guarded with arms crossed, Minho holds up his phone excitedly, Hangyeol stands tired in the middle. One ceiling fluorescent light flickers, harsh shadows. Tense, eerie. |
| `mystery02-S4-A` | jia | Medium close-up of Jia from the chest up, crossing her arms, trying to hide her right hand; on her right index fingertip, facing the viewer, a small strip of grey tape is stuck and clearly visible in the center of the image. In her other hand a small folding umbrella with a broken rib wrapped in grey tape. Her eyes look away, guarded. |
| `mystery02-S4-B` | — | Close-up of the bottom of a wooden dormitory door, covered with many thin short scratch marks, not human. Right next to it, a recycling bin with a plastic snack bag printed only with a fish drawing. Grey tape along the door gap. No people. Eerie. |
| `mystery02-E1` | jia | The taped door finally opened, torn tape hanging from the frame. Inside, an empty, tidy dorm room, the curtain moving slightly by the open window. Jia stands in the doorway seen from the side, holding the torn tape, quietly guilty. |
| `mystery02-E2` | — | Night, the dormitory 4th floor corridor almost pitch black. At the far end only the sealed door is visible, as if floating in the darkness, the grey tape faintly glowing. Unsettling horror mood. No people. |
| `mystery02-E3` | — | Inside the dorm room, low angle under the bed: a water bowl, an empty food bowl and a small bell on a ribbon, a few white cat hairs on the floor. Morning light through blinds. No people. |
| `mystery02-E4` | seoyun | Morning sunlight. Elevator doors opening. Seoyun stands inside with her hood up, holding a pet carrier to her chest; through the carrier's gap a cat's round glowing eyes look out. Her eyes are red from crying, a relieved small smile. Warm light breaking the eerie mood. The whole frame is this one moment. |

## 대사 컷
같은 장면 그림 + 인물 기준 그림을 첨부. `back` = 그 줄부터 장면 그림으로 돌아감 (1차 [line-cuts.md](line-cuts.md)와 같은 방식). 운영에는 관리자 API로 넣음(2026-12-11)

| 작품 | 장면 · 줄 | 저장할 이름 | 인물 | 프롬프트 |
|---|---|---|---|---|
| comedy01 | S1 · 2 | **comedy01-S1-2** | — | Flashback 30 days ago: a library reading room desk row where one backpack and scattered books and pens occupy three seats in a row, blank sticky notes on each chair. Comically guilty mood. No people. |
| comedy01 | S1 · 3 | 장면 그림으로 돌아감 | — | — |
| comedy01 | S2-A · 1 | **comedy01-S2-A-1** | boram | The viewer has flung open the reading room glass doors: rows of students seen from behind, all bent over books in dead silence, not yet noticing. Boram at the edge of the frame grabs the viewer's sleeve in panic. Tension before the storm. |
| comedy01 | S2-A · 3 | 장면 그림으로 돌아감 | — | — |
| comedy01 | S2-A · 5 | **comedy01-S2-A-5** | — | Far end of the reading room, a window seat with bright backlight from the big window: a swivel chair slowly turning toward the viewer, the sitter only a dark silhouette with spiky hair, dramatic like a villain reveal. Speed lines. |
| comedy01 | S3 · 6 | **comedy01-S3-6** | taepung | Taepung bouncing his shoulders in a taunting dance right at his window seat, eyes closed in smug bliss, one hand still making an L on his forehead, motion lines. |
| comedy01 | S3 · 7 | **comedy01-S3-7** | boram | Close-up of Boram's face frozen in horror, glasses slipping down, mouth hanging open, sweat drops flying, hugging her textbook. |
| comedy01 | S3 · 8 | 장면 그림으로 돌아감 | — | — |
| comedy01 | S4-A · 1 | **comedy01-S4-A-1** | — | First-person: the viewer's hands (plain grey sleeves) drop a backpack to the floor and roll up the sleeves, ready for battle, the library aisle ahead, dramatic wind lines, heroic low angle. |
| comedy01 | S4-A · 2 | 장면 그림으로 돌아감 | — | — |
| comedy01 | S4-B · 4 | **comedy01-S4-B-4** | librarian | Extreme close-up of the librarian's deadpan face behind her thin glasses, light glinting off the lenses so her eyes are hidden, chilling calm. |
| comedy01 | S4-B · 6 | 장면 그림으로 돌아감 | — | — |
| comedy01 | E1 · 3 | **comedy01-E1-3** | librarian | The librarian, completely deadpan, points one finger straight at the exit door; the viewer's view shakes; students in background cover their mouths. |
| comedy01 | E1 · 5 | 장면 그림으로 돌아감 | — | — |
| comedy01 | E4 · 2 | **comedy01-E4-2** | librarian | Daytime at the circulation desk, the expressionless librarian holds out a single small key toward the viewer, a tiny sparkle on the key, the faintest hint of kindness. |
| comedy01 | E4 · 4 | 장면 그림으로 돌아감 | — | — |
| mystery02 | S1 · 1 | **mystery02-S1-1** | — | Night, inside a dormitory elevator, first-person looking down at a smartphone glowing in the viewer's hands (plain dark sleeves), earphone cable. At the very edge of the view, in the dark back corner, the bottom of a hoodie and a pair of sneakers turned toward the wall, barely noticeable. Unsettling. |
| mystery02 | S1 · 2 | **mystery02-S1-2** | — | Night, a dark dormitory corridor seen from a doorway, the far end swallowed in darkness, a single strip of light under the last door, something faintly moving in that strip. No people visible. Eerie silence. |
| mystery02 | S1 · 3 | 장면 그림으로 돌아감 | — | — |
| mystery02 | S1 · 9 | **mystery02-S1-9** | — | First-person memory: the elevator mirror reflecting the viewer as only a very blurred, featureless dark shape lit from below by a phone screen (no lanyard, no ID card, no visible clothing details), and behind, in the reflection's corner, a deep dark hood facing the wall, sharper than everything else. Chilling. |
| mystery02 | S1 · 10 | 장면 그림으로 돌아감 | — | — |
| mystery02 | S2-A · 4 | **mystery02-S2-A-4** | — | Zoomed grainy security camera still of an elevator mirror: a person in a deep hood standing in the corner facing the wall, face never visible, the front of the hoodie strangely bulging as if holding something round. CRT scanlines, high contrast. |
| mystery02 | S2-A · 5 | 장면 그림으로 돌아감 | — | — |
| mystery02 | S3 · 5 | **mystery02-S3-5** | minho | Close-up of Minho grinning with excitement, holding his phone up horizontally to film the taped door, the phone's glare on his face, flickering fluorescent light above. |
| mystery02 | S3 · 6 | 장면 그림으로 돌아감 | — | — |
| mystery02 | S4-B · 3 | **mystery02-S4-B-3** | minho | Minho holding out his phone toward the viewer, the screen showing only a plain audio waveform with one sharp spike, his eyes wide and serious for once. |
| mystery02 | S4-B · 4 | 장면 그림으로 돌아감 | — | — |
| mystery02 | E1 · 4 | **mystery02-E1-4** | jia | Jia looking down, holding a long umbrella with a small cat-shaped charm dangling from the handle, guilty and tired, morning light from the open room behind her. |
| mystery02 | E1 · 5 | 장면 그림으로 돌아감 | — | — |
| mystery02 | E2 · 3 | **mystery02-E2-3** | — | Close-up of a smartphone in a dark room, the screen showing a vertical video of a dark corridor with a taped door at the end, a big blank red play button and many tiny blank comment bubbles, no readable text. Ominous viral glow. |
| mystery02 | E2 · 4 | 장면 그림으로 돌아감 | — | — |
| mystery02 | E3 · 1 | **mystery02-E3-1** | minho | In the corridor, Minho stepping back with both hands raised, panicking and protesting, phone still in one hand, in front of the closed door whose gaps are sealed with grey tape along the four edges only (no boards, no X shape). The door is still closed; nothing inside is visible. No bowls. |
| mystery02 | E3 · 3 | 장면 그림으로 돌아감 | — | — |
| mystery02 | E4 · 1 | **mystery02-E4-1** | — | A grainy black and white security camera monitor image, seen on a monitor screen: the elevator's back corner from above, a person in a deep hood facing the wall, face never visible, and from the gap at the front of the hoodie a tiny white cat paw and a small bell peek out. The viewer's finger points at that spot on the screen. CRT scanlines. |
| mystery02 | E4 · 4 | 장면 그림으로 돌아감 | — | — |

## 미스터리 대본을 다시 쓴 뒤 (2026-12-11)
[mystery-02-script.md](mystery-02-script.md)를 "왜 거울에만 찍혔나" 중심으로 다시 쓰며 줄 번호가 바뀜. 위 표의 미스터리 줄 번호는 처음 판 기준이고, 지금 배치는 아래 표(스크립트 `lines2b.py`). 새로 만든 2장 포함

| 이름 | 첨부 | 프롬프트 |
|---|---|---|
| **mystery02-S2A-film** | S2-A 장면 그림 | Extreme close-up of a grainy black and white security camera monitor image: the top corner of a brand-new elevator wall mirror. The mirror surface is clean and reflective; only in its very corner, a small triangle of clear protective plastic film that was not fully removed is curling up and away, catching a highlight. The curled film corner is clearly visible in the upper half. The rest of the mirror shows a dim reflection of the empty elevator. CRT scanlines, high contrast. No people. |
| **mystery02-S4B-stairs** | S4-B 장면 그림 | A dim dormitory emergency staircase seen from above, concrete steps descending into darkness, a single green-white emergency light. On the edge of one step in the upper half of the frame, a few strands of white cat fur caught on the anti-slip strip. No people, no animals. Eerie silence. |

| 장면 | 줄 → 그림 (`back` = 장면 그림으로 돌아감, 적지 않은 줄은 앞 그림을 이어 씀) |
|---|---|
| S1 | 6→mystery02-S1-1, 7→scene:S2-A, 9→mystery02-S1-9, 11→mystery02-S1-2, 12→back |
| S2-A | 3→mystery02-S2-A-4, 4→mystery02-S2A-film, 5→back |
| S3 | 7→mystery02-S3-5, 8→back |
| S4-B | 3→mystery02-S4-B-3, 4→mystery02-S4B-stairs, 5→back |
| E1 | 4→mystery02-E1-4, 5→back |
| E2 | 3→mystery02-E2-3, 4→back |
| E3 | 1→mystery02-E3-1, 3→back |
| E4 | 1→mystery02-E4-1, 6→back |

## 코미디 대본을 다시 쓴 뒤 (2026-12-11)
[comedy-01-script.md](comedy-01-script.md)를 더 황당하게 다시 쓰며 새 개그(두부, 반납 카트, 양말 문워크, 형광펜 심사, 포스트잇)에 맞는 컷 6장을 더 만듦. 줄 번호도 바뀌어 지금 배치는 아래 표(스크립트 `lines2c.py`)

| 이름 | 첨부 | 프롬프트 |
|---|---|---|
| **comedy01-tofu** | S1 장면 그림, boram | At the library entrance gate, The viewer's hands (plain grey sleeves) raise a block of plain white tofu in a clear unlabeled pack high up, at Boram's face height, like a sacred trophy, in the upper half of the frame. Boram stares at the tofu in total disbelief, glasses slipping, sweat drop. The lower 40% is only the dim floor and gate. Deadpan absurd. |
| **comedy01-cart** | S2-B 장면 그림, boram | First-person POV from inside the bottom shelf of a library book return cart, the viewer folded up among books, looking up through the cart's metal bars at Boram pushing the cart handle with a dead-tired face. Library shelves pass by. |
| **comedy01-barcode** | S2-B 장면 그림, librarian | First-person POV looking up from inside the bottom shelf of a library return cart: the expressionless librarian bends down and aims a handheld barcode scanner at the viewer, red scanner light, glasses glinting. Deadpan absurd. |
| **comedy01-moonwalk** | S4-A 장면 그림, taepung | Taepung moonwalking smoothly in white socks down the library aisle between desks, eyes closed in smug bliss, one hand making an L on his forehead; his sneakers are placed neatly side by side on the floor behind him. Motion lines. |
| **comedy01-scores** | S4-A 장면 그림, boram | Rows of students at reading room desks, all completely deadpan, each holding up a single highlighter pen vertically like a judge's score paddle (yellow, pink, lime). In the front row Boram, sweating and ashamed, holds up a green highlighter highest of all. |
| **comedy01-postits** | S4-B 장면 그림, taepung | Taepung frozen stiff at the window seat, eyes wide, sweat flying, desperately hiding a thick stack of blank yellow sticky notes behind his back, a few blank notes fluttering to the floor. Comic guilt. |

| 장면 | 줄 → 그림 |
|---|---|
| S1 | 2→comedy01-S1-2, 3→back, 5→comedy01-tofu, 8→back |
| S2-A | 1→comedy01-S2-A-1, 3→back, 6→comedy01-S2-A-5 |
| S2-B | 2→comedy01-cart, 4→comedy01-barcode, 6→back |
| S3 | 6→comedy01-S3-6, 7→comedy01-S3-7, 8→back |
| S4-A | 1→comedy01-S4-A-1, 2→back, 3→comedy01-moonwalk, 5→comedy01-scores, 8→back |
| S4-B | 4→comedy01-S4-B-4, 5→back, 8→comedy01-postits |
| E1 | 3→comedy01-E1-3, 5→back |
| E4 | 2→comedy01-E4-2, 4→back |

## 만들어 보고 알게 된 것 (2026-12-11)
- **컷이 나뉘거나 글자가 들어감**: 만화 그림체로 바꾸니 칸 나누기, 일본어 효과음, "30 DAYS LATER" 같은 자막, 문패 글자가 자주 생김 → 공통 문구에 "한 장, 칸·효과음·글자 없음"을 강하게 넣음 (위 공통 문구). 20장 중 10장을 다시 만듦
- **같은 인물이 장면마다 달라짐** (코미디 E1 사서): 그 장면에 나오는 인물은 모두 기준 그림을 첨부
- **단서 개수가 틀림** (미스터리 S2-B 우산 5개): 4개·6개로 자주 나옴 → "exactly 5 (five), not 4, not 6, 한 줄로 떨어져 세울 수 있게"로 적고 여러 장 중 고름. 그림을 만든 뒤 단서표([mystery-02-script.md](mystery-02-script.md))대로 하나씩 확인
- **단서가 대사 카드에 가려짐**: 우산꽂이가 화면 아래쪽에 그려짐 → "낮은 눈높이에서, 우산꽂이가 위쪽 절반을 채우게"로 구도를 지정
- **대사 컷이 다음 장면을 먼저 보여 줌** (미스터리 E3-1·E4-1): 문이 열리기 전 줄인데 방 안의 그릇이, 정체를 말하기 전 줄인데 서윤 얼굴이 나옴 → "아직 닫힌 문, 안은 안 보임"처럼 그 줄 시점에서 보이면 안 되는 것을 적음. 19장 중 3장 다시 만듦
- **개그의 핵심 물건도 위쪽 60%에** (코미디 두부): 손에 든 물건은 화면 아래에 그려지기 쉬워 대사 카드에 가려짐 → "얼굴 높이로 들어 올림"을 적음
- **기존 그림을 첨부하면 그 그림체가 따라옴**: 새 그림체 시험·기준 그림은 1차 그림을 첨부하지 않음
