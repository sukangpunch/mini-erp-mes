package com.minierp.core.document.config

import com.minierp.core.document.policy.FieldWordExpander
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource

/** 현장 말 용어집은 core 안의 파일이다(DOC-15). 틀린 줄이 있으면 켤 때 멈춘다. */
@Configuration
class FieldWordConfig {

    @Bean
    fun fieldWordExpander(): FieldWordExpander =
        FieldWordExpander(ClassPathResource(GLOSSARY).getContentAsString(Charsets.UTF_8))

    companion object {
        private const val GLOSSARY = "document/field-words.txt"
    }
}
