package com.medsdata.android

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Keep the human-facing time separate from the backend's ISO LocalDateTime JSON contract. */
internal object RecordPresentation {
    private val displayFormat = DateTimeFormatter.ofPattern("uuuuMMdd HHmmss").withResolverStyle(ResolverStyle.STRICT)
    private val wireFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss")

    fun displayTime(iso: String): String = LocalDateTime.parse(iso).format(displayFormat)

    fun wireTime(display: String): String = try {
        wireTime(LocalDateTime.parse(display.trim(), displayFormat))
    } catch (_: RuntimeException) {
        throw IllegalArgumentException("请输入有效时间，格式 yyyyMMdd HHmmss")
    }

    fun wireTime(value: LocalDateTime): String = value.format(wireFormat)

    fun newestFirst(records: List<Record>): List<Record> =
        records.sortedWith(compareByDescending<Record> { it.takenAt }.thenByDescending { it.id })
}
