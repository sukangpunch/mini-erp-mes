"""설정값. 환경 변수에서 읽는다. 키와 비밀값은 코드와 커밋에 두지 않는다."""

from typing import Literal

from pydantic import Field, SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="AGENT_")

    host: str = "127.0.0.1"
    port: int = 8000
    core_mcp_url: str = "http://localhost:8080/mcp"
    # core의 JWT_PUBLIC_KEY와 같은 값. 이름도 같게 둔다
    jwt_public_key: str = Field(validation_alias="JWT_PUBLIC_KEY")
    # 공급자와 모델은 코드에 박지 않는다(루트 CLAUDE.md)
    # openai_compatible: OpenAI 모양의 /v1/chat/completions를 내는 서버.
    # 기본은 로컬 mlxcel이고 Ollama, vLLM도 주소만 바꿔 붙는다
    llm_provider: Literal["openai_compatible", "gemini"] = "openai_compatible"
    llm_model: str
    # mlxcel의 기본 포트는 core와 같은 8080이라 8081로 띄운다
    llm_base_url: str = "http://127.0.0.1:8081/v1"
    # 로컬 서버는 키가 없어도 된다. 서버에 키를 걸었거나 gemini를 쓰면 넣는다
    llm_api_key: SecretStr | None = None
    max_tool_calls: int = 10
    # 승인을 기다리며 멈춘 대화를 저장하는 SQLite 파일(조각 2 결정 3). 깃에 올리지 않는다
    checkpoint_path: str = "data/checkpoints.sqlite"
