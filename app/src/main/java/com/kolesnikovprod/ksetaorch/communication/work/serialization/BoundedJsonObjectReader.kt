package com.kolesnikovprod.ksetaorch.communication.work.serialization

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Проверяет размер, глубину и уникальность ключей до разбора ответа модели.
 * Не исправляет JSON и не интерпретирует инструментальные поля.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
internal object BoundedJsonObjectReader {
    fun read(source: String, maxCharacters: Int, maxDepth: Int = 32): JsonObject {
        require(maxCharacters > 0 && maxDepth > 0)
        require(source.length <= maxCharacters) { "JSON response exceeds the $maxCharacters character limit." }
        val text = source.trim()
        require(text.startsWith('{') && text.endsWith('}')) { "Expected exactly one JSON object." }
        rejectAmbiguousOrDeepJson(text, maxDepth)
        return Json.parseToJsonElement(text) as? JsonObject
            ?: throw IllegalArgumentException("Expected exactly one JSON object.")
    }

    private fun rejectAmbiguousOrDeepJson(source: String, maxDepth: Int) {
        val stack = mutableListOf<Container>()
        var index = 0
        while (index < source.length) {
            when (val character = source[index]) {
                '{', '[' -> {
                    require(stack.size < maxDepth) { "JSON response exceeds the $maxDepth level depth limit." }
                    stack += Container(if (character == '{') '}' else ']', if (character == '{') mutableSetOf() else null)
                }
                '}', ']' -> {
                    require(stack.isNotEmpty() && stack.last().closing == character) { "Mismatched JSON container." }
                    stack.removeAt(stack.lastIndex)
                }
                '"' -> {
                    val start = index++
                    while (index < source.length && source[index] != '"') {
                        if (source[index] == '\\') index++
                        index++
                    }
                    require(index < source.length) { "Unterminated JSON string." }
                    var next = index + 1
                    while (next < source.length && source[next].isWhitespace()) next++
                    if (next < source.length && source[next] == ':') {
                        val keys = requireNotNull(stack.lastOrNull()?.keys) { "JSON key must belong to an object." }
                        val key = Json.decodeFromString<String>(source.substring(start, index + 1))
                        require(keys.add(key)) { "Duplicate JSON key: $key." }
                    }
                }
            }
            index++
        }
        require(stack.isEmpty()) { "Unterminated JSON container." }
    }

    private data class Container(val closing: Char, val keys: MutableSet<String>?)
}
