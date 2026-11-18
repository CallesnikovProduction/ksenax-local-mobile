package com.kolesnikovprod.ksetaorch.addons.catalog.serialization

import java.nio.ByteBuffer
import kotlinx.serialization.json.Json

internal fun ByteArray.decodeCatalogUtf8(): String = Charsets.UTF_8
    .newDecoder()
    .decode(ByteBuffer.wrap(this))
    .toString()

/**
 * Изолирует kotlinx.serialization от основного catalog-кода.
 *
 * @since 0.3
 */
internal class AddonCatalogDecoder(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = false
    },
) {

    fun decode(rawDocument: String): AddonCatalogDocument {
        return json.decodeFromString(
            deserializer = AddonCatalogDocument.serializer(),
            string = rawDocument,
        )
    }
}
