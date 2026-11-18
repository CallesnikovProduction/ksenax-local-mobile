package com.kolesnikovprod.ksetaorch.addons.presentation

import androidx.lifecycle.ViewModelStore
import com.kolesnikovprod.ksetaorch.addons.banner.AddonBannerRepository
import com.kolesnikovprod.ksetaorch.addons.coordination.AddonCoordinator
import com.kolesnikovprod.ksetaorch.addons.coordination.AddonUninstallRequest
import com.kolesnikovprod.ksetaorch.addons.download.AddonInstallProgress
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistry
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryRefreshMode
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceFailureKind
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceStatus
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import dev.openksenax.addons.contract.AddonId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddonCatalogViewModelTest {
    @Test
    fun repeatedRefreshSharesOneRequestAndOfflineResumePreservesItsError() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val registry = PendingRefreshRegistry()
            val model = AddonCatalogViewModel(
                registry = registry,
                coordinator = UnusedCoordinator,
                bannerRepository = AddonBannerRepository { _, _, _, _, _ -> error("No banners") },
                installedRecords = MutableStateFlow(emptyMap()),
            )
            store.put("addons", model)

            model.refresh()
            runCurrent()
            model.refresh()
            runCurrent()
            assertEquals(listOf(AddonRegistryRefreshMode.FORCE_REMOTE), registry.modes)

            registry.completeRefresh.complete(Unit)
            runCurrent()
            val message = "Нет подключения к интернету. Каталог обновить не удалось"
            assertEquals(message, model.uiState.value.actionMessage)
            assertFalse(model.uiState.value.isRefreshing)

            model.onHostResumed()
            runCurrent()
            assertEquals(
                listOf(AddonRegistryRefreshMode.FORCE_REMOTE, AddonRegistryRefreshMode.CACHE_ONLY),
                registry.modes,
            )
            assertEquals(message, model.uiState.value.actionMessage)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class PendingRefreshRegistry : AddonRegistry {
        override val state = MutableStateFlow(AddonRegistryState(isInitialized = true))
        val modes = mutableListOf<AddonRegistryRefreshMode>()
        val completeRefresh = CompletableDeferred<Unit>()

        override suspend fun refresh(mode: AddonRegistryRefreshMode): AddonRegistryState {
            modes += mode
            state.value = state.value.copy(isRefreshing = true)
            if (mode == AddonRegistryRefreshMode.FORCE_REMOTE) completeRefresh.await()
            state.value = state.value.copy(
                isRefreshing = false,
                catalogStatus = AddonRegistrySourceStatus.Stale(
                    errorMessage = "Catalog is cached",
                    failureKind = AddonRegistrySourceFailureKind.NETWORK_UNAVAILABLE,
                ),
            )
            return state.value
        }

        override suspend fun ensureInitialized() = state.value
        override fun authorizationState(packageName: String?) = state.value
    }

    private object UnusedCoordinator : AddonCoordinator {
        override suspend fun requestInstall(addonId: AddonId, onProgress: (AddonInstallProgress) -> Unit) =
            error("Unexpected install")
        override suspend fun requestUninstall(addonId: AddonId) = error("Unexpected uninstall")
        override suspend fun completeUninstall(request: AddonUninstallRequest) = error("Unexpected uninstall")
        override suspend fun open(addonId: AddonId) = error("Unexpected open")
        override suspend fun setEnabled(addonId: AddonId, enabled: Boolean) = error("Unexpected management")
        override suspend fun getRuntimeStatus(addonId: AddonId) = error("Unexpected management")
    }
}
