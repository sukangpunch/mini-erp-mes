"""정답지의 질문을 LLM 이 검색어로 다듬게 한다 (#218, 다음 길 D 의 흉내).

에이전트가 search_documents 를 부를 때 사람의 말을 검색어로 바꾸는 일을 따로 떼어 잰다. 바꾸는 것은 질문의 글뿐이고
조건(filters), 정답지, 검색 경로는 그대로 둔다. 프롬프트에는 에이전트가 보는 도구 설명과 문서 용어만 주고,
현장 말 사전(field-words.md)이나 원문은 주지 않는다. 사전은 다른 길(F)이라 섞지 않는다.

    uv run --no-project --with pyyaml python -I core/db/document-eval/experiments/rewrite_queries.py . \
        [--base-url http://127.0.0.1:8081] [--model Qwen3.8-27B-4bit]

결과는 core/db/document-eval/results/{날짜}-rewrite-{모델}.yaml 에 쓰고, evaluate.py --queries 로 잰다.
"""

import argparse
import hashlib
import json
import re
import sys
import urllib.request
from datetime import datetime
from pathlib import Path

import yaml

# 에이전트가 보는 search_documents 의 설명(core/.../mcp/document/tool/DocumentTools.kt)과 프롬프트의 문서 용어 한 줄
TOOL = (
    "search_documents: 법령(산업안전보건법, 산업안전보건기준에 관한 규칙, 근로기준법, 하도급법)과 사내 문서(설비 관리 기준서, "
    "작업표준서, 불량 조치 가이드, 사내 절차)에서 질문과 뜻이 가까운 조각을 찾는다. 법령은 조 하나, 사내 문서는 절 하나가 조각 하나다."
)
SYSTEM = f"""너는 자동차 외장 플라스틱 부품(사출성형과 조립) 공장의 운영 에이전트다. 아래 검색 도구를 쓴다.

{TOOL}

사람의 질문을 받으면 이 도구의 query 로 넣을 검색어 한 줄만 쓴다.
- 현장에서 쓰는 말, 줄임말, 외래어는 문서에 쓰일 표준 용어로 바꾼다.
- 질문이 실제로 알고 싶은 것(조치, 기준, 절차, 법의 의무 등)을 드러내는 낱말을 넣는다.
- 설비 번호, 금형 코드, 품목 이름처럼 문서를 고르는 이름은 뜻에 필요할 때만 남긴다.
- 설명이나 따옴표 없이 검색어 한 줄만 답한다."""


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("repo", type=Path)
    parser.add_argument("--base-url", default="http://127.0.0.1:8081")
    parser.add_argument("--model", default="Qwen3.8-27B-4bit")
    args = parser.parse_args()

    questions = yaml.safe_load((args.repo / "core/db/document-eval/questions.yaml").read_text(encoding="utf-8"))[
        "questions"
    ]
    rewritten = []
    for q in questions:
        text = chat(args.base_url, args.model, q["question"])
        rewritten.append({"id": q["id"], "original": q["question"], "query": text})
        print(f"{q['id']} {text}", flush=True)

    out = args.repo / "core/db/document-eval/results" / f"{datetime.now():%Y-%m-%d-%H%M}-rewrite-{args.model}.yaml"
    out.write_text(
        yaml.safe_dump(
            {
                "model": args.model,
                "prompt_fingerprint": hashlib.sha256(SYSTEM.encode()).hexdigest()[:12],
                "prompt": SYSTEM,
                "queries": rewritten,
            },
            allow_unicode=True,
            sort_keys=False,
            width=1000,
        ),
        encoding="utf-8",
    )
    print(f"\n{out.relative_to(args.repo)} 에 썼습니다")
    return 0


def chat(base_url: str, model: str, question: str) -> str:
    body = {
        "model": model,
        "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": question}],
        "temperature": 0,
        "max_tokens": 1024,
        "chat_template_kwargs": {"enable_thinking": False},
    }
    req = urllib.request.Request(
        base_url + "/v1/chat/completions",
        data=json.dumps(body, ensure_ascii=False).encode(),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=600) as response:
        text = json.loads(response.read())["choices"][0]["message"]["content"]
    text = re.sub(r"<think>.*?</think>", "", text, flags=re.DOTALL).strip()
    return text.splitlines()[0].strip().strip('"') if text else ""


if __name__ == "__main__":
    sys.exit(main())
