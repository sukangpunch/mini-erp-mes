package com.minierp.core.master.controller

import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.dto.response.ItemResponse
import com.minierp.core.master.service.ItemService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/master/items")
class ItemController(
    private val itemService: ItemService,
) {

    /** 품목 목록. 수주를 넣는 화면은 완제품(type=FINISHED)만 고른다. */
    @GetMapping
    fun getAll(
        @RequestParam(required = false) type: ItemType?,
    ): List<ItemResponse> = itemService.getAll(type)
}
