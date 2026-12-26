"""POST /agent/chat: 토큰을 먼저 보고, 질문을 읽고, 답의 모양을 지킨다."""

from fastapi.testclient import TestClient

from agent.api.app import create_app
from agent.config.auth import TokenError
from agent.graph.graph import Answer
from agent.service.runner import AgentUnavailable

asked: list[tuple[str, str]] = []


def verify(token: str) -> str:
    if token == "human":
        raise TokenError(403, "TOKEN_NOT_ALLOWED", "이 토큰으로는 부를 수 없는 주소입니다")
    if token != "agent":
        raise TokenError(401, "UNAUTHENTICATED", "로그인이 필요합니다")
    return "1"


async def run_agent(question: str, token: str) -> Answer:
    if question == "core가 토큰을 거절":
        raise TokenError(401, "UNAUTHENTICATED", "로그인이 필요합니다")
    if question == "core 꺼짐":
        raise AgentUnavailable("CORE_UNAVAILABLE", "core에 닿지 못했습니다")
    asked.append((question, token))
    return Answer(answer="위험한 수주가 없습니다.", tool_calls=["get_delivery_risk"])


client = TestClient(create_app(verify, run_agent))


def post(body: object, token: str | None = "agent") -> tuple[int, dict[str, object]]:
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    response = client.post("/agent/chat", json=body, headers=headers)
    return response.status_code, response.json()


def test_에이전트용_토큰과_질문이면_답과_부른_도구를_돌려준다() -> None:
    status, body = post({"question": "이번 주 납기 위험은?"})

    assert status == 200
    assert body == {"answer": "위험한 수주가 없습니다.", "toolCalls": ["get_delivery_risk"]}
    assert asked[-1] == ("이번 주 납기 위험은?", "agent")


def test_토큰이_없으면_질문을_읽기_전에_401() -> None:
    status, body = post({}, token=None)

    assert status == 401
    assert body["code"] == "UNAUTHENTICATED"


def test_사람용_토큰이면_403() -> None:
    status, body = post({"question": "질문"}, token="human")

    assert status == 403
    assert body["code"] == "TOKEN_NOT_ALLOWED"


def test_질문이_비었거나_너무_길면_400_INVALID_REQUEST() -> None:
    for question in ["", "가" * 2001]:
        status, body = post({"question": question})
        assert status == 400
        assert body["code"] == "INVALID_REQUEST"


def test_core에_닿지_못하면_503() -> None:
    status, body = post({"question": "core 꺼짐"})

    assert status == 503
    assert body == {"code": "CORE_UNAVAILABLE", "message": "core에 닿지 못했습니다", "details": []}


def test_core가_토큰을_거절하면_그_상태를_돌려준다() -> None:
    status, body = post({"question": "core가 토큰을 거절"})

    assert status == 401
    assert body["code"] == "UNAUTHENTICATED"


def test_본문이_UTF8이_아니면_400_INVALID_REQUEST() -> None:
    response = client.post(
        "/agent/chat",
        content=b"\xff\xfe{",
        headers={"Authorization": "Bearer agent", "Content-Type": "application/json"},
    )

    assert response.status_code == 400
    assert response.json()["code"] == "INVALID_REQUEST"
