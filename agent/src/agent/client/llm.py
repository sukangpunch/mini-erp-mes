"""설정값으로 LLM을 만든다. 그래프는 무엇이 만들어졌는지 모른다."""

from langchain_core.language_models import BaseChatModel
from langchain_google_genai import ChatGoogleGenerativeAI
from langchain_openai import ChatOpenAI
from pydantic import SecretStr

from agent.config.settings import Settings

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
