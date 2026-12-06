package com.kolesnikovprod.ksetaorch.download.platform

import android.content.Context
import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.usecase.OKxFunctionGemmaInstallUseCase
import com.kolesnikovprod.ksetaorch.download.usecase.OKxGemma4E2BInstallUseCase
import com.kolesnikovprod.ksetaorch.download.usecase.OKxVoskRuSmallInstallUseCase

/**
 * Background composition root для target-specific install use case.
 *
 * Android Worker нельзя снабдить объектами ViewModel composition tree после
 * смерти процесса, поэтому он восстанавливает только нужный use case по
 * стабильному [OKxInstallTarget].
 *
 * @since 0.3
 */
internal object ModelInstallUseCaseFactory {

    fun create(
        context: Context,
        installTarget: OKxInstallTarget,
    ): OKxModelInstallUseCase {
        val appContext = context.applicationContext

        return when (installTarget) {
            OKxInstallTarget.GEMMA_4_E2B ->
                OKxGemma4E2BInstallUseCase(appContext)

            OKxInstallTarget.FUNCTION_GEMMA_270M ->
                OKxFunctionGemmaInstallUseCase(appContext)

            OKxInstallTarget.VOSK_RU_SMALL ->
                OKxVoskRuSmallInstallUseCase(appContext)
        }
    }

    fun targetById(targetId: String): OKxInstallTarget? {
        return OKxInstallTarget.entries.firstOrNull { target ->
            target.id == targetId
        }
    }
}
