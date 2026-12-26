"""설정값으로 공급자를 고른다."""

import pytest
from langchain_google_genai import ChatGoogleGenerativeAI
from langchain_openai import ChatOpenAI

from agent.client.llm import build_llm
from agent.config.settings import Settings


def settings(**values: object) -> Settings:
    return Settings.model_validate({"JWT_PUBLIC_KEY": "x", "llm_model": "m", **values})


def test_기본은_OpenAI_호환_주소의_로컬_서버다() -> None:
    llm = build_llm(settings())

    assert isinstance(llm, ChatOpenAI)
    assert llm.openai_api_base == "http://127.0.0.1:8081/v1"


def test_gemini는_키가_있어야_만든다() -> None:
    assert isinstance(build_llm(settings(llm_provider="gemini", llm_api_key="k")), ChatGoogleGenerativeAI)
    with pytest.raises(ValueError):
        build_llm(settings(llm_provider="gemini"))
