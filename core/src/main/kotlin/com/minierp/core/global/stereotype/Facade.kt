package com.minierp.core.global.stereotype

import org.springframework.stereotype.Component

/**
 * 이 클래스가 파사드라는 표시. 여러 업무의 서비스를 한 흐름으로 엮는 클래스에 `@Component` 대신 붙인다.
 *
 * 스프링의 `@Service` 처럼 `@Component` 를 감싼 것이라 빈으로 등록되는 것은 같다.
 * 클래스 머리만 보고 파사드인 것을 알게 한다. 2단계에서 파사드 전체에 무엇을 걸 때(걸린 시간, 호출 기록) 이것을 잡는다.
 * 입구가 부르는 안쪽 파사드(LinePlanningFacade 등)도 달고 있어, 입구만 재려면 따로 가려야 한다.
 * `facade` 패키지에 있는 것과 이것을 단 것이 같은지는 LayerDependencyUnitTest 가 본다.
 *
 * `@Transactional` 을 함께 묶지 않는다. 파사드마다 트랜잭션이 다르다. 줄마다 따로 커밋하려고 일부러 트랜잭션을 두지 않는 입구도 있다.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
@Component
annotation class Facade
