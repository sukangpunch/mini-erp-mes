"""에이전트 서버를 띄운다."""

import uvicorn

from agent.api.app import create_app
from agent.client.llm import build_llm
from agent.client.mcp_tools import load_read_only_tools
from agent.config.auth import load_verification_key, verify_agent_token
from agent.config.settings import Settings
from agent.service.runner import make_runner


def main() -> None:
    settings = Settings()  # type: ignore[call-arg]
    key = load_verification_key(settings.jwt_public_key)

    async def load_tools(token: str) -> list:  # type: ignore[type-arg]
        return await load_read_only_tools(settings.core_mcp_url, token)

    run = make_runner(build_llm(settings), load_tools, settings.max_tool_calls)
    app = create_app(lambda token: verify_agent_token(token, key), run)
    uvicorn.run(app, host=settings.host, port=settings.port)
