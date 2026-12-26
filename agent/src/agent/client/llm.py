"""설정값으로 LLM을 만든다. 그래프는 무엇이 만들어졌는지 모른다."""

import google.genai.errors
import httpx
import openai
from langchain_core.language_models import BaseChatModel
from langchain_google_genai import ChatGoogleGenerativeAI
from langchain_google_genai._common import GoogleGenerativeAIError
from langchain_openai import ChatOpenAI
from pydantic import SecretStr

from agent.config.settings import Settings

# LLM 서버가 답하지 못한 것으로 보는 예외. 이것 말고는 우리 코드의 버그로 본다.
# openai 클라이언트는 연결 오류를 OpenAIError로 감싼다(안에서 쓰는 HTTP 라이브러리는 httpx2다)
LLM_ERRORS: tuple[type[Exception], ...] = (
    openai.OpenAIError,
    GoogleGenerativeAIError,
    google.genai.errors.APIError,  # Gemini의 4xx, 5xx. GoogleGenerativeAIError의 하위가 아니다
    httpx.HTTPError,
)

# 키를 받지 않는 로컬 서버에도 OpenAI 클라이언트는 빈 키를 허락하지 않는다
NO_KEY = SecretStr("local")


def build_llm(settings: Settings) -> BaseChatModel:
    if settings.llm_provider == "openai_compatible":
        return ChatOpenAI(
            model=settings.llm_model,
            base_url=settings.llm_base_url,
            api_key=settings.llm_api_key or NO_KEY,
            temperature=0,
        )
    if settings.llm_api_key is None:
        raise ValueError("gemini에는 AGENT_LLM_API_KEY가 필요합니다")
    return ChatGoogleGenerativeAI(model=settings.llm_model, api_key=settings.llm_api_key, temperature=0)
