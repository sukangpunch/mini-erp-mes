"""문서 검색의 원문 전부를 core 의 넣기 API 로 보낸다 (#215, DOC-02).

원문은 core 이미지에 싣지 않고 저장소의 core/documents/ 에만 둔다. 이 스크립트가 그 아래의
마크다운 전부를 한 번에 보내면 core 가 지문을 견줘 바뀐 문서만 다시 임베딩해 넣고,
보내지 않은 문서는 지운다. 그래서 늘 전부를 보낸다.

    python3 -I core/db/document-sources/send_documents.py . [--base-url http://localhost:8080]

로그인에는 사람의 아이디와 비밀번호가 필요하다. 환경 변수 MINIERP_LOGIN_ID, MINIERP_PASSWORD 에서
읽고, 없으면 묻는다. 비밀번호와 받은 토큰은 화면에 찍지 않는다.
"""

from __future__ import annotations

import argparse
import getpass
import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

SOURCE_DIR = Path("core/documents")
LOGIN_PATH = "/api/auth/login"
SYNC_PATH = "/api/document/documents"
# 바뀐 문서를 임베딩하는 동안 기다린다. 처음 넣을 때는 조각 1,500개쯤을 한 번에 임베딩한다
TIMEOUT_SECONDS = 1800


def main() -> int:
    parser = argparse.ArgumentParser(
        description="core/documents 의 원문 전부를 core 로 보낸다"
    )
    parser.add_argument("repo", type=Path, help="저장소의 맨 위")
    parser.add_argument("--base-url", default="http://localhost:8080")
    args = parser.parse_args()

    documents = read_documents(args.repo / SOURCE_DIR)
    if not documents:
        print(
            f"{SOURCE_DIR} 에 원문이 없습니다. 빈 목록을 보내면 모두 지워지므로 멈춥니다",
            file=sys.stderr,
        )
        return 1

    token = login(args.base_url)
    status, body = request(
        args.base_url + SYNC_PATH, "PUT", {"documents": documents}, token
    )
    if status != 200:
        print(f"넣지 못했습니다 ({status})", file=sys.stderr)
        print(json.dumps(body, ensure_ascii=False, indent=2), file=sys.stderr)
        return 1

    print(f"원문 {len(documents)}개를 보냈습니다")
    print(
        f"새로 넣음 {body['created']}, 바꿈 {body['replaced']}, 그대로 {body['unchanged']}, "
        f"지움 {body['deleted']}, 새 조각 {body['chunkCount']}"
    )
    return 0


def read_documents(source_dir: Path) -> list[dict[str, str]]:
    # path 는 core 가 틀린 곳을 알릴 때 쓴다. 저장소 안의 자리로 보낸다
    return [
        {
            "path": str(path.relative_to(source_dir)),
            "content": path.read_text(encoding="utf-8"),
        }
        for path in sorted(source_dir.rglob("*.md"))
    ]


def login(base_url: str) -> str:
    login_id = os.environ.get("MINIERP_LOGIN_ID") or input("로그인 아이디: ")
    password = os.environ.get("MINIERP_PASSWORD") or getpass.getpass("비밀번호: ")
    status, body = request(
        base_url + LOGIN_PATH, "POST", {"loginId": login_id, "password": password}, None
    )
    if status != 200:
        raise SystemExit(f"로그인하지 못했습니다 ({status} {body.get('code', '')})")
    return str(body["accessToken"])


def request(
    url: str, method: str, payload: dict, token: str | None
) -> tuple[int, dict]:
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT_SECONDS) as response:
            return response.status, json.loads(response.read() or b"{}")
    except urllib.error.HTTPError as error:
        raw = error.read()
        try:
            return error.code, json.loads(raw or b"{}")
        except json.JSONDecodeError:
            return error.code, {"body": raw.decode("utf-8", "replace")[:500]}
    except urllib.error.URLError as error:
        raise SystemExit(f"core 에 닿지 못했습니다: {error.reason}") from None


if __name__ == "__main__":
    sys.exit(main())
