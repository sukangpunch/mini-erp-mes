"""/agent/chat과 이어 가기: 토큰을 먼저 보고, 본문을 읽고, 답의 모양을 지킨다."""

from fastapi.testclient import TestClient

from agent.api.app import create_app
from agent.config.auth import TokenError
from agent.graph.graph import Answer, ConversationNotFound, ConversationNotWaiting
from agent.service.runner import AgentUnavailable

asked: list[tuple[str, str]] = []
resumed: list[tuple[str, str, str]] = []


def verify(token: str) -> str:
    if token == "human":
        raise TokenError(403, "TOKEN_NOT_ALLOWED", "이 토큰으로는 부를 수 없는 주소입니다")
    if token not in ("agent", "other-agent"):
        raise TokenError(401, "UNAUTHENTICATED", "로그인이 필요합니다")
    return "1"


class FakeAgent:
    async def chat(self, question: str, token: str) -> Answer:
        if question == "core가 토큰을 거절":
            raise TokenError(401, "UNAUTHENTICATED", "로그인이 필요합니다")
        if question == "core 꺼짐":
            raise AgentUnavailable("CORE_UNAVAILABLE", "core에 닿지 못했습니다")
        asked.append((question, token))
        if question == "옮겨 줘":
            return Answer("변경안 #12를 올렸습니다.", ["propose_work_order_change"], "c7", "WAITING_APPROVAL", 12)
        return Answer("위험한 수주가 없습니다.", ["get_delivery_risk"], "c1")

    async def resume(self, conversation_id: str, decision: str, token: str) -> Answer:
        if conversation_id == "nope":
            raise ConversationNotFound(conversation_id)
        if conversation_id == "ended":
            raise ConversationNotWaiting(conversation_id)
        resumed.append((conversation_id, decision, token))
        return Answer("옮겼습니다.", ["propose_work_order_change", "execute_change"], conversation_id, "ANSWERED", 12)


client = TestClient(create_app(verify, FakeAgent()))


def post(body: object, token: str | None = "agent", path: str = "/agent/chat") -> tuple[int, dict[str, object]]:
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    response = client.post(path, json=body, headers=headers)
    return response.status_code, response.json()


def test_에이전트용_토큰과_질문이면_대화_번호와_답과_부른_도구를_돌려준다() -> None:
    status, body = post({"question": "이번 주 납기 위험은?"})

    assert status == 200
    assert body == {
        "conversationId": "c1",
        "status": "ANSWERED",
        "answer": "위험한 수주가 없습니다.",
        "toolCalls": ["get_delivery_risk"],
        "changeRequestId": None,
    }
    assert asked[-1] == ("이번 주 납기 위험은?", "agent")


def test_변경안을_올리면_승인을_기다린다는_상태와_변경안_번호를_돌려준다() -> None:
    status, body = post({"question": "옮겨 줘"})

    assert status == 200
    assert body["status"] == "WAITING_APPROVAL"
    assert body["changeRequestId"] == 12
    assert body["conversationId"] == "c7"


def test_다른_사람의_에이전트용_토큰으로도_결과를_실어_이어_간다() -> None:
    status, body = post({"decision": "APPROVED"}, token="other-agent", path="/agent/chat/c7/resume")

    assert status == 200
    assert body["status"] == "ANSWERED"
    assert resumed[-1] == ("c7", "APPROVED", "other-agent")


def test_이어_가기의_결과가_두_값이_아니면_400() -> None:
    status, body = post({"decision": "MAYBE"}, path="/agent/chat/c7/resume")

    assert status == 400
    assert body["code"] == "INVALID_REQUEST"


def test_없는_대화는_404_끝난_대화는_409() -> None:
    assert post({"decision": "APPROVED"}, path="/agent/chat/nope/resume")[1]["code"] == "CONVERSATION_NOT_FOUND"
    status, body = post({"decision": "APPROVED"}, path="/agent/chat/ended/resume")
    assert status == 409
    assert body["code"] == "CONVERSATION_NOT_WAITING"


def test_이어_가기도_토큰을_먼저_본다() -> None:
    assert post({}, token=None, path="/agent/chat/c7/resume")[0] == 401
    assert post({"decision": "APPROVED"}, token="human", path="/agent/chat/c7/resume")[0] == 403


def test_토큰이_없으면_질문을_읽기_전에_401() -> None:
    status, body = post({}, token=None)

    assert status == 401
    assert body["code"] == "UNAUTHENTICATED"


def test_사람용_토큰이면_403() -> None:
    status, body = post({"question": "질문"}, token="human")

    assert status == 403
    assert body["code"] == "TOKEN_NOT_ALLOWED"


def test_질문이_비었거나_너무_길면_400_INVALID_REQUEST() -> None:
    assert post({"question": ""})[1]["code"] == "INVALID_REQUEST"
    assert post({"question": "가" * 2001})[1]["code"] == "INVALID_REQUEST"
    assert post({})[0] == 400


def test_core가_꺼져_있으면_503() -> None:
    status, body = post({"question": "core 꺼짐"})

    assert status == 503
    assert body["code"] == "CORE_UNAVAILABLE"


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
