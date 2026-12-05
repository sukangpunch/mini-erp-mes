"""브로커 연결이 보내기의 실패를 남기고, 끌 때 보낸 것의 확인을 기다리는지 본다.

paho 클라이언트를 가짜로 바꿔 끼운다.
"""

import logging
from dataclasses import dataclass, field

import paho.mqtt.client as mqtt

from simulator.shell.broker import Broker


@dataclass
class FakeInfo:
    rc: int = mqtt.MQTT_ERR_SUCCESS
    waited: list[float] = field(default_factory=list)

    def wait_for_publish(self, timeout: float | None = None) -> None:
        self.waited.append(timeout or 0.0)


@dataclass
class FakeClient:
    rc: int = mqtt.MQTT_ERR_SUCCESS
    connected: bool = True
    infos: list[FakeInfo] = field(default_factory=list)
    calls: list[str] = field(default_factory=list)

    def publish(self, topic: str, payload: bytes, qos: int, retain: bool) -> FakeInfo:
        info = FakeInfo(self.rc)
        self.infos.append(info)
        return info

    def is_connected(self) -> bool:
        return self.connected

    def disconnect(self) -> None:
        self.calls.append("disconnect")

    def loop_stop(self) -> None:
        self.calls.append("loop_stop")


def _broker(client: FakeClient) -> Broker:
    broker = Broker(host="localhost", port=1883, username="u", password="p", client_id="test", subscriptions=[])
    broker._client = client  # type: ignore[assignment]
    return broker


def test_끌_때는_마지막으로_보낸_사건의_확인을_기다린_뒤에_끊는다():
    client = FakeClient()
    broker = _broker(client)
    broker.publish("factory/eq01/cycle", b"{}", 1)
    broker.publish("factory/eq01/cycle", b"{}", 1)

    broker.stop()

    assert client.infos[0].waited == []
    assert client.infos[1].waited
    assert client.calls == ["disconnect", "loop_stop"]


def test_계측값은_끌_때_기다리지_않는다():
    client = FakeClient()
    broker = _broker(client)
    broker.publish("factory/eq01/telemetry", b"{}", 0)

    broker.stop()

    assert client.infos[0].waited == []


def test_끊겨_있으면_기다리지_않고_끈다():
    client = FakeClient(connected=False)
    broker = _broker(client)
    broker.publish("factory/eq01/cycle", b"{}", 1)

    broker.stop()

    assert client.infos[0].waited == []
    assert client.calls == ["disconnect", "loop_stop"]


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
