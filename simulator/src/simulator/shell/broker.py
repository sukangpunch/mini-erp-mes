"""브로커와의 연결 하나. core가 건 시계와 작업지시 목록을 받고, 찍은 사건을 보낸다.

paho-mqtt는 메시지를 자기 뒷스레드에서 받는다. 그 스레드는 받은 것을 줄에 넣기만 하고 엔진을 만지지 않는다.
엔진은 1초 바퀴를 도는 주 스레드 하나만 만진다(follow_loop). 그래서 목록은 늘 엔진이 멈춰 있는 바퀴 사이에 들어간다.

retained 메시지는 와일드카드 구독에 전달되지 않으므로(RabbitMQ) 21개 토픽을 정확한 이름으로 구독한다.
"""

import logging
import queue
from dataclasses import dataclass
from typing import Any

import paho.mqtt.client as mqtt

log = logging.getLogger(__name__)

CLOCK_TOPIC = "factory/clock"
ORDER_TOPIC = "factory/{}/order"


def order_topic(machine: str) -> str:
    return ORDER_TOPIC.format(machine)


def machine_of(topic: str) -> str:
    """`factory/{설비}/order`의 설비 코드."""
    return topic.split("/")[1]


def topics(machines: list[str]) -> list[str]:
    return [CLOCK_TOPIC, *(order_topic(m) for m in machines)]


@dataclass(frozen=True)
class Received:
    topic: str
    payload: bytes


class Broker:
    def __init__(
        self,
        *,
        host: str,
        port: int,
        username: str,
        password: str,
        client_id: str,
        subscriptions: list[str],
    ) -> None:
        self._host = host
        self._port = port
        self._subscriptions = subscriptions
        self._received: queue.Queue[Received] = queue.Queue()
        self._client = mqtt.Client(
            callback_api_version=mqtt.CallbackAPIVersion.VERSION2,
            client_id=client_id,
            protocol=mqtt.MQTTv5,
        )
        self._client.username_pw_set(username, password)
        # 처음 붙지 못해도, 끊겨도 1초부터 30초까지 늘려 가며 다시 붙는다(core와 같은 간격)
        self._client.reconnect_delay_set(min_delay=1, max_delay=30)
        self._client.on_connect = self._on_connect
        self._client.on_disconnect = self._on_disconnect
        self._client.on_message = self._on_message

    def start(self) -> None:
        # 브로커가 아직 없어도 기다리지 않고 뜬다. 뒷스레드가 붙을 때까지 다시 해 본다
        self._client.connect_async(self._host, self._port, keepalive=60, clean_start=True)
        self._client.loop_start()

    def stop(self) -> None:
        self._client.disconnect()
        self._client.loop_stop()

    def publish(self, topic: str, payload: bytes, qos: int) -> None:
        """끊겨 있어도 QoS 1은 paho가 메모리에 들고 있다가 다시 붙으면 보낸다. QoS 0은 버린다."""
        self._client.publish(topic, payload, qos=qos, retain=False)

    def drain(self) -> list[Received]:
        """지금까지 받은 것을 받은 순서대로 꺼낸다."""
        items: list[Received] = []
        while True:
            try:
                items.append(self._received.get_nowait())
            except queue.Empty:
                return items

    # ───────────── paho의 뒷스레드에서 불린다 ─────────────

    def _on_connect(self, client: mqtt.Client, userdata: Any, flags: Any, reason_code: Any, properties: Any) -> None:
        if reason_code.is_failure:
            log.warning("브로커가 연결을 받지 않았다: %s", reason_code)
            return
        log.info("브로커에 붙었다: %s:%s", self._host, self._port)
        # 새 세션으로 붙으므로 붙을 때마다 다시 구독한다. 구독하면 retained를 곧바로 받는다
        client.subscribe([(topic, 1) for topic in self._subscriptions])

    def _on_disconnect(self, client: mqtt.Client, userdata: Any, flags: Any, reason_code: Any, properties: Any) -> None:
        log.warning("브로커와 끊겼다. 다시 붙는다: %s", reason_code)

    def _on_message(self, client: mqtt.Client, userdata: Any, message: mqtt.MQTTMessage) -> None:
        self._received.put(Received(message.topic, bytes(message.payload)))
