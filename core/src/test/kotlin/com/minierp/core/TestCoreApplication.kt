package com.minierp.core

import org.springframework.boot.fromApplication
import org.springframework.boot.with

// 로컬에서 Testcontainers 의 Oracle 을 붙여 띄울 때 쓴다.
fun main(args: Array<String>) {
    fromApplication<CoreApplication>().with(TestcontainersConfiguration::class).run(*args)
}
