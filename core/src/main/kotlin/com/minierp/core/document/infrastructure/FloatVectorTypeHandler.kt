package com.minierp.core.document.infrastructure

import oracle.jdbc.OracleType
import org.apache.ibatis.type.BaseTypeHandler
import org.apache.ibatis.type.JdbcType
import java.sql.CallableStatement
import java.sql.PreparedStatement
import java.sql.ResultSet

/**
 * 조각의 좌표(VECTOR(1024, FLOAT32))를 float 배열 그대로 주고받는다.
 * 글("[0.1, …]")로 넘기면 1024개가 10KB 넘는 글이 되어 4000바이트의 한계를 따로 다뤄야 한다. 매퍼 XML 의 그 칸에만 적어 쓴다.
 */
class FloatVectorTypeHandler : BaseTypeHandler<FloatArray>() {

    override fun setNonNullParameter(
        ps: PreparedStatement,
        i: Int,
        parameter: FloatArray,
        jdbcType: JdbcType?,
    ) = ps.setObject(i, parameter, OracleType.VECTOR_FLOAT32)

    override fun getNullableResult(
        rs: ResultSet,
        columnName: String,
    ): FloatArray? = rs.getObject(columnName, FloatArray::class.java)

    override fun getNullableResult(
        rs: ResultSet,
        columnIndex: Int,
    ): FloatArray? = rs.getObject(columnIndex, FloatArray::class.java)

    override fun getNullableResult(
        cs: CallableStatement,
        columnIndex: Int,
    ): FloatArray? = cs.getObject(columnIndex, FloatArray::class.java)
}
