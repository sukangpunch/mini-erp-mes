"""에이전트 서버를 띄운다."""

import asyncio
from pathlib import Path

import uvicorn
from langchain_core.tools import BaseTool
from langgraph.checkpoint.sqlite.aio import AsyncSqliteSaver

from agent.api.app import create_app
from agent.client.llm import build_llm
from agent.client.mcp_tools import load_tools
from agent.config.auth import load_verification_key, verify_agent_token
from agent.config.settings import Settings
from agent.service.runner import AgentService


async def serve(settings: Settings) -> None:
    key = load_verification_key(settings.jwt_public_key)

    async def tools_for(token: str) -> list[BaseTool]:
        return await load_tools(settings.core_mcp_url, token)

    Path(settings.checkpoint_path).parent.mkdir(parents=True, exist_ok=True)
    # 저장 도구는 서버가 켜져 있는 동안 연결 하나를 연다
    async with AsyncSqliteSaver.from_conn_string(settings.checkpoint_path) as saver:
        service = AgentService(build_llm(settings), tools_for, settings.max_tool_calls, saver)
        app = create_app(lambda token: verify_agent_token(token, key), service)
        await uvicorn.Server(uvicorn.Config(app, host=settings.host, port=settings.port)).serve()


def main() -> None:
    asyncio.run(serve(Settings()))  # type: ignore[call-arg]
