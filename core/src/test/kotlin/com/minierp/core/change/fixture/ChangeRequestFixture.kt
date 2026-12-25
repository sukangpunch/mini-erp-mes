package com.minierp.core.change.fixture

import org.springframework.stereotype.Component

/**
 * 커밋하는 변경안 테스트의 뒤를 치운다. 변경안은 작업지시, 설비, 사용자를 가리키므로(외래키) 그것들보다 먼저 지운다.
 * 변경안은 한 번에 하나만 기다리므로(APV-09) 남겨 두면 다음 테스트의 등록이 막힌다.
 */
@Component
class ChangeRequestFixture(
    private val changeRequestFixtureMapper: ChangeRequestFixtureMapper,
) {

    fun 변경안을_지운다() {
        // 호출 기록이 변경안을 가리킨다(외래키). 기록은 그것을 만든 테스트가 사람과 함께 지운다
        changeRequestFixtureMapper.unlinkCallLogs()
        changeRequestFixtureMapper.deleteChangeRequests()
    }
}
