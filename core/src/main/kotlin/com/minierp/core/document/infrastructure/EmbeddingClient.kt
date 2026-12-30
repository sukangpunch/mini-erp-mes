package com.minierp.core.document.infrastructure

/** 글을 좌표로 바꾸는 곳. 넣을 때와 찾을 때 같은 모델이어야 거리가 뜻이 있다(DOC-03). 테스트는 가짜로 바꾼다. */
interface EmbeddingClient {

    /** 좌표를 만드는 모델. 문서 카드에 적어 두고 바뀌면 다시 넣는다 */
    val model: String

    /** 글마다 좌표 하나를 보낸 순서로 돌려준다. 닿지 못하면 EMBEDDING_UNAVAILABLE 을 던진다 */
    fun embed(texts: List<String>): List<FloatArray>
}
