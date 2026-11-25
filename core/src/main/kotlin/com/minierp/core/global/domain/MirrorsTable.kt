package com.minierp.core.global.domain

/**
 * 이 타입이 테이블 하나와 같은 칸을 가진다는 표시. 도메인 타입에 붙인다.
 *
 * MyBatis 는 테이블과 같은 모양의 클래스를 요구하지 않는다. 그래도 테이블을 다루는 코드에는
 * 그 테이블과 같은 칸을 가진 타입을 둔다. 코드에서 테이블의 모습이 보이고, 나중에 JPA 로 옮기게 되면
 * 엔티티의 바탕이 된다.
 *
 * 붙인 타입의 칸은 그 테이블의 칸과 이름(낙타 표기로 바꾼 것), 빈 값을 허용하는지, 타입의 종류가 같아야 한다.
 * DomainMirrorIntegrationTest 가 실제 Oracle 의 테이블과 맞춰 본다. 칸을 더하거나 빼고 한쪽만 고치면 실패한다.
 *
 * @param value 테이블의 이름. 소문자 snake_case
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class MirrorsTable(val value: String)
