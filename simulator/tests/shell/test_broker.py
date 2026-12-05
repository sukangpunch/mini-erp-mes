"""브로커 연결이 보내기의 실패를 남기고, 끌 때 보낸 사건의 확인을 기다리는지 본다.

paho 클라이언트를 가짜로 바꿔 끼운다. 확인(PUBACK)이 오는 것은 가짜 확인 객체의 published를 바꿔 흉내 낸다.
"""

import logging
from dataclasses import dataclass, field

import paho.mqtt.client as mqtt

from simulator.shell.broker import Broker


@dataclass
class FakeInfo:
    rc: int = mqtt.MQTT_ERR_SUCCESS
    published: bool = False
    # 몇 번 물어본 뒤에 확인이 오는지. None이면 오지 않는다
    confirm_after: int | None = None
    asked: int = 0

    def is_published(self) -> bool:
        self.asked += 1
        if self.confirm_after is not None and self.asked > self.confirm_after:
            self.published = True
        return self.published


@dataclass
class FakeClient:
    rc: int = mqtt.MQTT_ERR_SUCCESS
    confirm_after: int | None = 0
    infos: list[FakeInfo] = field(default_factory=list)
    calls: list[str] = field(default_factory=list)

    def publish(self, topic: str, payload: bytes, qos: int, retain: bool) -> FakeInfo:
        info = FakeInfo(self.rc, confirm_after=self.confirm_after)
        self.infos.append(info)
        return info

    def disconnect(self) -> None:
        self.calls.append("disconnect")

    def loop_stop(self) -> None:
        self.calls.append("loop_stop")


def _broker(client: FakeClient) -> Broker:
    broker = Broker(host="localhost", port=1883, username="u", password="p", client_id="test", subscriptions=[])
    broker._client = client  # type: ignore[assignment]
    return broker


def test_끌_때는_보낸_사건이_모두_확인될_때까지_기다린_뒤에_끊는다(caplog):
    client = FakeClient(confirm_after=3)
    broker = _broker(client)
    broker.publish("factory/eq01/cycle", b"{}", 1)
    broker.publish("factory/eq02/status", b"{}", 1)

    with caplog.at_level(logging.WARNING):
        broker.stop(timeout=1.0)

    assert all(info.published for info in client.infos)
    assert client.calls == ["disconnect", "loop_stop"]
    assert caplog.text == ""


def test_뒤의_사건이_먼저_확인되어도_앞의_사건을_기다린다():
    client = FakeClient(confirm_after=None)
    broker = _broker(client)
    broker.publish("factory/eq01/cycle", b"{}", 1)
    broker.publish("factory/eq01/status", b"{}", 1)
    client.infos[1].published = True
    client.infos[0].confirm_after = 2

    broker.stop(timeout=1.0)

    assert client.infos[0].published


def test_끊긴_동안_줄에_넣은_사건도_다시_붙어_확인될_때까지_기다린다():
    client = FakeClient(rc=mqtt.MQTT_ERR_NO_CONN, confirm_after=3)
    broker = _broker(client)
    broker.publish("factory/eq01/cycle", b"{}", 1)

    broker.stop(timeout=1.0)

    assert client.infos[0].published


def test_제한_시간_안에_확인되지_않은_사건의_수를_남기고_끈다(caplog):
    client = FakeClient(confirm_after=None)
    broker = _broker(client)
    broker.publish("factory/eq01/cycle", b"{}", 1)
    broker.publish("factory/eq01/cycle", b"{}", 1)

    with caplog.at_level(logging.WARNING):
        broker.stop(timeout=0.1)

    assert "2" in caplog.text
    assert client.calls == ["disconnect", "loop_stop"]


def test_계측값은_끌_때_기다리지_않는다(caplog):
    client = FakeClient(confirm_after=None)
    broker = _broker(client)
    broker.publish("factory/eq01/telemetry", b"{}", 0)

    with caplog.at_level(logging.WARNING):
        broker.stop(timeout=0.1)

    assert caplog.text == ""


def test_줄이_가득_차_버려진_사건은_로그에_남긴다(caplog):
    broker = _broker(FakeClient(rc=mqtt.MQTT_ERR_QUEUE_SIZE))

    with caplog.at_level(logging.ERROR):
        broker.publish("factory/eq01/cycle", b"{}", 1)

    assert "factory/eq01/cycle" in caplog.text


def test_끊긴_동안_줄에_넣은_것은_실패로_남기지_않는다(caplog):
    broker = _broker(FakeClient(rc=mqtt.MQTT_ERR_NO_CONN))

    with caplog.at_level(logging.ERROR):
        broker.publish("factory/eq01/cycle", b"{}", 1)

    assert caplog.text == ""
