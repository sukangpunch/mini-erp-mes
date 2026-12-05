# 시뮬레이터 이미지. core가 건 시계와 작업지시 목록을 받아 따라 찍는다(`simulator follow`).
# 빌드: infra/ 에서 `docker compose build simulator` (맥락은 simulator/ 폴더)
# 이미지 태그는 2026-12-05에 Docker Hub와 uv의 릴리스에서 확인했다. uv는 build-system의 uv_build(0.11)와 같은 줄을 쓴다

FROM ghcr.io/astral-sh/uv:0.11.33 AS uv

FROM python:3.14.10-slim-trixie
# GHCR 이 이 이미지를 저장소에 잇는다
LABEL org.opencontainers.image.source=https://github.com/sukangpunch/mini-erp-mes
COPY --from=uv /uv /bin/uv
ENV UV_COMPILE_BYTECODE=1 \
    UV_LINK_MODE=copy \
    UV_NO_DEV=1 \
    PYTHONUNBUFFERED=1 \
    TZ=Asia/Seoul
WORKDIR /app
# 의존성을 먼저 설치해 두면 코드만 바뀌었을 때 이 층을 다시 쓴다
COPY pyproject.toml uv.lock ./
RUN uv sync --locked --no-install-project
# 설비와 행동의 기준표는 src 옆의 data/에서 읽는다(master.DATA_DIR)
COPY data ./data
COPY src ./src
RUN uv sync --locked
ENV PATH="/app/.venv/bin:$PATH"
# 찍은 메시지와 정답지를 남기는 곳. Compose가 볼륨을 붙인다
RUN useradd --create-home --uid 1000 simulator && mkdir -p /app/out && chown simulator /app/out
USER simulator
ENTRYPOINT ["simulator", "follow"]
CMD ["--out", "/app/out"]
