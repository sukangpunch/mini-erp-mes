"""찍은 사건을 계약의 토픽과 QoS로 보내고, 정답지만 파일에 남기는지 본다. 브로커 없이 가짜 발행자로 돌린다.

브로커에 정말 닿는지는 Compose로 띄워 확인한다.
"""

import json
from dataclasses import dataclass, field

from simulator.core.messages import Answer, Charge, Cycle, Inspection, Status, Telemetry
from simulator.shell.sinks import MqttSink
from tests.helpers import kst

AT = kst("2026-07-03T14:05:12.418")


@dataclass
class FakePublisher:
    sent: list[tuple[str, dict, int]] = field(default_factory=list)

    def publish(self, topic: str, payload: bytes, qos: int) -> None:
        self.sent.append((topic, json.loads(payload), qos))


def _answer() -> Answer:
    return Answer("A-1", "BREAKDOWN", "random", "eq01", AT, AT + 60_000, "WO-1", {"reason": "히터 단선"})


def test_사건은_설비와_종류의_토픽으로_QoS_1로_보낸다(tmp_path):
    publisher = FakePublisher()
    sink = MqttSink(publisher, tmp_path / "answers.jsonl")

    sink.write(
        [
            Cycle("eq01", 1, AT, "WO-1", 55214, None),
            Status("eq02", 1, AT, "DOWN", "취출 걸림"),
            Inspection("eq03", 1, AT, "WO-2", {"SHORT_SHOT": 1}),
            Charge("eq04", 1, AT, "R-ASA", "LOT-R-ASA-2643A7", 25.0),
        ],
        [],
    )
    sink.close()

    assert [(topic, qos) for topic, _, qos in publisher.sent] == [
        ("factory/eq01/cycle", 1),
        ("factory/eq02/status", 1),
        ("factory/eq03/inspection", 1),
        ("factory/eq04/charge", 1),
    ]
    assert publisher.sent[0][1]["equipment"] == "eq01"
    assert publisher.sent[0][1]["at"] == "2026-07-03T14:05:12.418"


def test_계측값은_QoS_0으로_보낸다(tmp_path):
    publisher = FakePublisher()
    sink = MqttSink(publisher, tmp_path / "answers.jsonl")

    sink.write([Telemetry("eq01", AT, "RUNNING", 0.5, None)], [])
    sink.close()

    assert [(topic, qos) for topic, _, qos in publisher.sent] == [("factory/eq01/telemetry", 0)]


def test_엔진이_찍은_순서대로_보낸다(tmp_path):
    publisher = FakePublisher()
    sink = MqttSink(publisher, tmp_path / "answers.jsonl")

    sink.write([Cycle("eq01", seq, AT + seq, "WO-1", 55000, None) for seq in (1, 2, 3)], [])
    sink.write([Cycle("eq01", 4, AT + 4, "WO-1", 55000, None)], [])
    sink.close()

    assert [payload["seq"] for _, payload, _ in publisher.sent] == [1, 2, 3, 4]


def test_정답지는_보내지_않고_파일에만_남긴다(tmp_path):
    publisher = FakePublisher()
    sink = MqttSink(publisher, tmp_path / "answers.jsonl")

    sink.write([], [_answer()])
    sink.close()

    assert publisher.sent == []
    lines = (tmp_path / "answers.jsonl").read_text(encoding="utf-8").splitlines()
    assert [json.loads(line)["id"] for line in lines] == ["A-1"]


def test_처음으로_되돌리면_정답지를_새_파일에_쓰고_앞_파일은_그대로_둔다(tmp_path):
    # RST-08. 지난 공장의 정답과 새 공장의 정답이 한 파일에 섞이면 평가셋이 틀린 정답을 가져간다
    sink = MqttSink(FakePublisher(), tmp_path / "first" / "answers.jsonl")
    sink.write([], [_answer()])

    sink.reopen(tmp_path / "second" / "answers.jsonl")
    sink.write([], [_answer(), _answer()])
    sink.close()

    assert len((tmp_path / "first" / "answers.jsonl").read_text(encoding="utf-8").splitlines()) == 1
    assert len((tmp_path / "second" / "answers.jsonl").read_text(encoding="utf-8").splitlines()) == 2
