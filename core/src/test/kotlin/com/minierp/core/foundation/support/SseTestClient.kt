package com.minierp.core.foundation.support

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.stream.Stream

/**
 * SSE 를 실제 포트로 받아 이벤트 하나씩 꺼내 주는 시험 도우미. 끝없이 흐르는 응답이라 MockMvc 로는 받기 어렵다.
 * 빈 줄로 끝나는 덩어리 하나가 이벤트 하나다. 주석(`:` 로 시작하는 줄)만 있는 덩어리는 comment 로 담는다.
 */
class SseTestClient(
    url: String,
) : AutoCloseable {

    private val events = LinkedBlockingQueue<SseEvent>()
    private val response: CompletableFuture<HttpResponse<Stream<String>>>

    init {
        val request = HttpRequest.newBuilder(URI.create(url)).header("Accept", "text/event-stream").GET().build()
        response = HttpClient.newHttpClient().sendAsync(request, HttpResponse.BodyHandlers.ofLines())
        // 응답이 이미 와 있으면 thenAccept 는 이 생성자의 스레드에서 끝없는 스트림을 읽어 돌아오지 않는다. 따로 읽는다
        response.thenAcceptAsync({ readEvents(it.body()) }, READER)
    }

    /** 다음 이벤트. 기다려도 오지 않으면 null 이다. */
    fun next(timeout: Duration = WAIT): SseEvent? = events.poll(timeout.toMillis(), TimeUnit.MILLISECONDS)

    /** 빈 신호(heartbeat)와 주석이 아닌 다음 이벤트. */
    fun nextNamed(timeout: Duration = WAIT): SseEvent? {
        val deadline = System.nanoTime() + timeout.toNanos()
        while (true) {
            val left = deadline - System.nanoTime()
            if (left <= 0) return null
            val event = events.poll(left, TimeUnit.NANOSECONDS) ?: return null
            if (event.name != null && event.name != HEARTBEAT) return event
        }
    }

    override fun close() {
        response.cancel(true)
        response.thenAccept { it.body().close() }
    }

    private fun readEvents(lines: Stream<String>) {
        var name: String? = null
        val data = StringBuilder()
        var comment: String? = null
        lines.forEach { line ->
            when {
                line.isEmpty() -> {
                    if (name != null || data.isNotEmpty() || comment != null) events.add(SseEvent(name, data.toString(), comment))
                    name = null
                    data.clear()
                    comment = null
                }
                line.startsWith(":") -> comment = line.removePrefix(":").trim()
                line.startsWith("event:") -> name = line.removePrefix("event:").trim()
                line.startsWith("data:") -> data.append(line.removePrefix("data:"))
            }
        }
    }

    data class SseEvent(
        val name: String?,
        val data: String,
        val comment: String?,
    )

    companion object {
        private val WAIT = Duration.ofSeconds(5)
        private const val HEARTBEAT = "heartbeat"

        // 스트림 하나를 끝날 때까지 붙들고 읽으므로 공용 스레드 풀을 쓰지 않는다
        private val READER: Executor = Executors.newVirtualThreadPerTaskExecutor()
    }
}
