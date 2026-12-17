package com.minierp.core.auth.mapper

import com.minierp.core.auth.domain.AppUser
import org.apache.ibatis.annotations.Mapper

@Mapper
interface AppUserMapper {

    /** 사용자 번호를 시퀀스에서 먼저 받는다. */
    fun findNextAppUserId(): Long

    fun insertAppUser(user: AppUser)

    /** 없으면 null 이다. */
    fun findByLoginId(loginId: String): AppUser?

    /** 없으면 null 이다. */
    fun findByUserId(userId: Long): AppUser?
}
