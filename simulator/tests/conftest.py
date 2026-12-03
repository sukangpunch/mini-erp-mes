import pytest

from simulator.core.master import Factory, load_factory


@pytest.fixture(scope="session")
def factory() -> Factory:
    return load_factory()
