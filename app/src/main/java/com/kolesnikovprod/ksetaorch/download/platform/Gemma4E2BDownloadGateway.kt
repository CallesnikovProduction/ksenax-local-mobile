package com.kolesnikovprod.ksetaorch.download.platform

import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget

/**
 * **Gateway для загрузки Gemma 4 E2B в формате LiteRT-LM.**
 *
 * Определяет спецификацию закреплённого `.litertlm`-артефакта.
 * Общая работа с DownloadManager и файловой системой
 * делегируется [SingleFileModelDownloadGateway].
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class Gemma4E2BDownloadGateway(
    context: android.content.Context,
) : SingleFileModelDownloadGateway(
    context  = context,
    artifact = ModelArtifactSpec(
        url                  = GEMMA_4_E2B_URL,
        localFileName        = GEMMA_4_E2B_FILE_NAME,
        storageDirectoryName = OKxInstallTarget.GEMMA_4_E2B.storageDirectoryName,
        expectedSizeBytes    = GEMMA_4_E2B_SIZE_BYTES,
        expectedSha256       = GEMMA_4_E2B_SHA256,
    ),
) {

    companion object {

        // ARTIFACT SPECIFICATION / СПЕЦИФИКАЦИЯ АРТЕФАКТА

        /** URL закреплённого артефакта Gemma 4 E2B. */
        const val GEMMA_4_E2B_URL =
            "https://huggingface.co/litert-community/" +
                    "gemma-4-E2B-it-litert-lm/resolve/361a401/" +
                    "gemma-4-E2B-it.litertlm"

        /** Локальное имя файла модели. */
        const val GEMMA_4_E2B_FILE_NAME =
            "openksenax_gemma_4_e2b_it.litertlm"

        /** Ожидаемый размер файла модели в байтах. */
        const val GEMMA_4_E2B_SIZE_BYTES = 2_588_147_712L

        /** Ожидаемый SHA-256 файла модели. */
        const val GEMMA_4_E2B_SHA256 =
            "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"
    }
}
