"""에이전트용 토큰 검증. core가 서명한 JWT를 검증 키로 보고, scope가 agent인 것만 받는다(AUTH-07, AUTH-08)."""

import base64

import jwt
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.rsa import RSAPublicKey

# core의 AccessTokenIssuer.ISSUER와 같다
ISSUER = "mini-erp-mes-core"
AGENT_SCOPE = "agent"


class TokenError(Exception):
    def __init__(self, status: int, code: str, message: str) -> None:
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message


def load_verification_key(base64_der: str) -> RSAPublicKey:
    """core의 JWT_PUBLIC_KEY와 같은 값(X.509 DER의 base64)을 읽는다."""
    key = serialization.load_der_public_key(base64.b64decode(base64_der))
    if not isinstance(key, RSAPublicKey):
        raise ValueError("검증 키가 RSA 공개 키가 아닙니다")
    return key


def verify_agent_token(token: str, key: RSAPublicKey) -> str:
    """통과하면 토큰의 사용자 번호(sub)를 돌려준다."""
    try:
        claims = jwt.decode(token, key, algorithms=["RS256"], issuer=ISSUER, options={"require": ["exp", "iss", "sub"]})
    except jwt.PyJWTError as e:
        raise TokenError(401, "UNAUTHENTICATED", "로그인이 필요합니다") from e
    if claims.get("scope") != AGENT_SCOPE:
        raise TokenError(403, "TOKEN_NOT_ALLOWED", "이 토큰으로는 부를 수 없는 주소입니다")
    return str(claims["sub"])
