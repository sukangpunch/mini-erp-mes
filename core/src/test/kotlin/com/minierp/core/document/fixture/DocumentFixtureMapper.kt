package com.minierp.core.document.fixture

import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

/** 문서 검색의 테스트가 DB 에 남은 것을 보고 치우는 매퍼. */
@Mapper
interface DocumentFixtureMapper {

    @Select("SELECT COUNT(*) FROM document_chunk WHERE document_id = #{documentId}")
    fun countChunks(documentId: Long): Long

    @Select("SELECT chunk_id FROM document_chunk c JOIN document d ON d.document_id = c.document_id WHERE d.document_code = #{documentCode} ORDER BY c.chunk_no")
    fun findChunkIds(documentCode: String): List<Long>

    @Select("SELECT section_label FROM document_chunk c JOIN document d ON d.document_id = c.document_id WHERE d.document_code = #{documentCode} ORDER BY c.chunk_no")
    fun findSectionLabels(documentCode: String): List<String>

    @Select("SELECT document_code FROM document ORDER BY document_code")
    fun findDocumentCodes(): List<String>

    @Select("SELECT e.equipment_code FROM document d JOIN equipment e ON e.equipment_id = d.equipment_id WHERE d.document_code = #{documentCode}")
    fun findEquipmentCode(documentCode: String): String?

    @Update("UPDATE document SET embedding_model = #{embeddingModel} WHERE document_code = #{documentCode}")
    fun updateEmbeddingModel(
        documentCode: String,
        embeddingModel: String,
    )

    @Delete("DELETE FROM document_chunk")
    fun deleteChunks()

    @Delete("DELETE FROM document")
    fun deleteDocuments()
}
