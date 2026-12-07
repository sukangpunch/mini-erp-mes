package com.minierp.core.master.service

import com.minierp.core.master.domain.Line
import com.minierp.core.master.mapper.LineMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class LineService(
    private val lineMapper: LineMapper,
) {

    /** 라인 전부. 줄 번호의 순서다(SCR-04). */
    @Transactional(readOnly = true)
    fun findAll(): List<Line> = lineMapper.findAll()
}
