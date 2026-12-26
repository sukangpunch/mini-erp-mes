"""토큰 검증: 에이전트용만 통과한다(AUTH-07, AUTH-08)."""

import pytest

from agent.config.auth import TokenError, load_verification_key, verify_agent_token
from tests.helpers import KeyPair

KEYS = KeyPair()
KEY = load_verification_key(KEYS.public_base64)


def test_에이전트용_토큰은_통과하고_사용자_번호를_돌려준다() -> None:
    assert verify_agent_token(KEYS.token(), KEY) == "1"


def test_사람용_토큰은_403_TOKEN_NOT_ALLOWED() -> None:
    with pytest.raises(TokenError) as e:
        verify_agent_token(KEYS.token(scope="human"), KEY)
    assert (e.value.status, e.value.code) == (403, "TOKEN_NOT_ALLOWED")


def test_scope가_없는_옛_토큰은_403_TOKEN_NOT_ALLOWED() -> None:
    with pytest.raises(TokenError) as e:
        verify_agent_token(KEYS.token(scope=None), KEY)
    assert (e.value.status, e.value.code) == (403, "TOKEN_NOT_ALLOWED")


@pytest.mark.parametrize(
    "token",
    [
        KEYS.token(expires_in=-60),
        KeyPair().token(),
        KEYS.token(issuer="someone-else"),
        "not-a-jwt",
    ],
    ids=["만료", "다른_키의_서명", "다른_발급자", "모양이_틀림"],
)
def test_만료되거나_서명이_틀리거나_발급자가_다르면_401_UNAUTHENTICATED(token: str) -> None:
    with pytest.raises(TokenError) as e:
        verify_agent_token(token, KEY)
    assert (e.value.status, e.value.code) == (401, "UNAUTHENTICATED")
