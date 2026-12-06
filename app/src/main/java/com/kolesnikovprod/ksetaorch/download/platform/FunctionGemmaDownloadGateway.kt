package com.kolesnikovprod.ksetaorch.download.platform

import android.content.Context
import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget

/**
 * Gateway загрузки FunctionGemma 270M Mobile Actions для LiteRT-LM.
 *
 * Передаёт базовому [SingleFileModelDownloadGateway] закреплённую
 * спецификацию артефакта: URL, имя файла, директорию, размер и SHA-256.
 *
 * Общая логика загрузки, проверки целостности и установки
 * реализована в базовом gateway.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class FunctionGemmaDownloadGateway(
    context: Context,
) : SingleFileModelDownloadGateway(
    context = context,
    artifact = ModelArtifactSpec(
        url = FUNCTION_GEMMA_URL,
        localFileName = FUNCTION_GEMMA_FILE_NAME,
        storageDirectoryName = OKxInstallTarget.FUNCTION_GEMMA_270M.storageDirectoryName,
        expectedSizeBytes = FUNCTION_GEMMA_SIZE_BYTES,
        expectedSha256 = FUNCTION_GEMMA_SHA256,
    ),
) {

    companion object {

        // ARTIFACT SPECIFICATION / СПЕЦИФИКАЦИЯ АРТЕФАКТА

        /** Закреплённая ревизия репозитория Hugging Face. */
        const val FUNCTION_GEMMA_REVISION =
            "82d0f654a6270c518d16c600edce3136221b3347"

        /** HTTPS-адрес LiteRT-LM артефакта FunctionGemma. */
        const val FUNCTION_GEMMA_URL =
            "https://huggingface.co/litert-community/" +
                    "functiongemma-mobile-actions_q8_ekv1024.litertlm/resolve/" +
                    "$FUNCTION_GEMMA_REVISION/mobile-actions_q8_ekv1024.litertlm"

        /** Локальное имя файла модели. */
        const val FUNCTION_GEMMA_FILE_NAME =
            "openksenax_functiongemma_270m_mobile_actions_q8_ekv1024.litertlm"

        /** Ожидаемый размер артефакта в байтах. */
        const val FUNCTION_GEMMA_SIZE_BYTES = 284_426_240L

        /** Ожидаемая SHA-256 сумма артефакта. */
        const val FUNCTION_GEMMA_SHA256 =
            "92109695f911d1872fa8ae07c1e3ff0ed70f2c3d1690d410ec6db8587c2ab409"
    }
}
