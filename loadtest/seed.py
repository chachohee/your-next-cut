"""부하 테스트용 시드 (docs/03-implementation/load-test.md)

1) 대본 두 편(docs/01-planning/stories/*-script.md)을 관리자 API로 넣고 공개
   - 미디어는 형식만 맞는 가짜 key (API는 key 형식만 검사, 그림은 R2가 주므로 API 부하와 무관)
2) --history N: 이미 N개 세션이 쌓인 상태를 SQL로 만듦 (엔딩 분포·도감 쿼리가 데이터 양에 따라 느려지는지 보려고)

사용:
  export ADMIN_PASSWORD_HASH=$(htpasswd -bnBC 10 "" loadtest-pass | tr -d ':\\n' | sed 's/^\\$2y/$2a/')
  docker compose -f loadtest/compose.yaml up -d --build
  python3 loadtest/seed.py --history 100000
"""
import argparse, http.cookiejar, json, os, re, subprocess, sys, urllib.error, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STORIES = os.path.join(ROOT, "docs/01-planning/stories")
GENRES = {"로맨스": "ROMANCE", "일상": "SLICE_OF_LIFE", "미스터리·추리": "MYSTERY"}

ap = argparse.ArgumentParser()
ap.add_argument("--api", default="http://localhost:18080/api/admin")
ap.add_argument("--password", default="loadtest-pass")
ap.add_argument("--history", type=int, default=0, help="미리 쌓아 둘 세션 수")
args = ap.parse_args()

jar = http.cookiejar.CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
csrf = None


def call(method, path, body=None):
    req = urllib.request.Request(args.api + path, data=json.dumps(body).encode() if body is not None else None, method=method)
    req.add_header("Content-Type", "application/json")
    if csrf:
        req.add_header("X-CSRF-TOKEN", csrf)
    try:
        with opener.open(req) as r:
            raw = r.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        sys.exit(f"{method} {path} -> {e.code} {e.read().decode()}")


def parse(path):
    text = open(path, encoding="utf-8").read()
    info = dict(re.findall(r"^\| (작품 제목|한 줄 소개|장르|1화 제목) \| (.+?) \|$", text, re.M))
    scenes = []
    for block in re.split(r"^## ", text, flags=re.M)[1:]:
        m = re.match(r"((?:S\d(?:-[AB])?)|E\d)\. (.+)", block)
        if not m:
            continue
        code, heading = m.groups()
        sc = {"code": code, "heading": heading, "dialogue": [], "next": None, "hint": None}
        sc["summary"] = re.search(r"^요약: (.+)$", block, re.M).group(1).strip()
        h = re.search(r"^힌트\(도감\): (.+)$", block, re.M)
        sc["hint"] = h.group(1).strip() if h else None
        for speaker, line in re.findall(r"^\| (?!화자|---)(.+?) \| (.+) \|$", block, re.M):
            sc["dialogue"].append({"speaker": None if speaker == "—" else speaker, "text": line.strip()})
        sc["choices"] = re.findall(r"^- [AB]\. (.+?) → (\S+)$", block, re.M)
        n = re.search(r"^다음 장면: (\S+) \(자동\)", block, re.M)
        sc["next"] = n.group(1) if n else None
        scenes.append(sc)
    return info, scenes


def load(script, prefix, results):
    info, scenes = parse(os.path.join(STORIES, script))
    genres = [GENRES[g.replace("(대표)", "").strip()] for g in info["장르"].split(",")]
    body = {"title": info["작품 제목"], "logline": info["한 줄 소개"], "primaryGenreCode": genres[0], "genreCodes": genres}
    story = call("POST", "/stories", body)
    ep = call("POST", f"/stories/{story['id']}/episodes", {"title": info["1화 제목"]})
    ids = {}
    for sc in scenes:
        ids[sc["code"]] = call("POST", f"/episodes/{ep['id']}/scenes", {"code": sc["code"], "summary": sc["summary"],
                               "dialogue": sc["dialogue"], "nextSceneId": None, "ending": None})["id"]
    for sc in scenes:
        ending = None
        if sc["code"].startswith("E"):
            ending = {"title": re.sub(r"\s*\(.*\)$", "", sc["heading"]).strip(), "hint": sc["hint"],
                      "result": results.get(sc["code"]), "hidden": "숨겨진" in sc["heading"] or sc["code"] == "E4"}
        call("PATCH", f"/scenes/{ids[sc['code']]}", {"code": sc["code"], "summary": sc["summary"], "dialogue": sc["dialogue"],
             "nextSceneId": ids[sc["next"]] if sc["next"] else None, "ending": ending,
             "mediaKey": f"scenes/loadtest-{prefix}-{sc['code'].lower()}.webp"})
        for label, target in sc["choices"]:
            call("POST", f"/scenes/{ids[sc['code']]}/choices", {"label": label, "toSceneId": ids[target]})
    call("PUT", f"/episodes/{ep['id']}/start-scene", {"sceneId": ids["S1"]})
    call("PATCH", f"/stories/{story['id']}", {**body, "coverKey": f"covers/loadtest-{prefix}.webp"})
    v = call("GET", f"/episodes/{ep['id']}/validation")
    if not v["valid"]:
        sys.exit(f"{info['작품 제목']} 검증 실패: {v['checks']}")
    call("POST", f"/episodes/{ep['id']}/publish")
    print(f"공개: {info['작품 제목']} (story {story['id']}, episode {ep['id']})")


csrf = call("GET", "/csrf")["token"]
call("POST", "/login", {"username": "loadtest", "password": args.password})
csrf = call("GET", "/csrf")["token"]
load("romance-01-script.md", "romance01", {})
load("mystery-01-script.md", "mystery01", {"E1": "CORRECT", "E2": "WRONG", "E3": "PARTIAL", "E4": "CORRECT"})

if args.history:
    sql = open(os.path.join(os.path.dirname(__file__), "history.sql"), encoding="utf-8").read()
    # compose exec는 compose.yaml의 필수 변수(ADMIN_PASSWORD_HASH)를 다시 요구해서 컨테이너에 바로 접속
    subprocess.run(["docker", "exec", "-i", "ync-loadtest-mysql-1", "mysql", "-uroot", "-ploadtest-root", "--default-character-set=utf8mb4", "your_next_cut"],
                   input=f"SET @n = {args.history};\n{sql}", text=True, check=True)
    print(f"이력: 세션 {args.history:,}개")
