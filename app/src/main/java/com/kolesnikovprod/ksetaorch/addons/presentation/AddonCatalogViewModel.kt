package com.kolesnikovprod.ksetaorch.addons.presentation

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kolesnikovprod.ksetaorch.addons.banner.AddonBannerLoadResult
import com.kolesnikovprod.ksetaorch.addons.banner.AddonBannerRepository
import com.kolesnikovprod.ksetaorch.addons.coordination.AddonActionFailure
import com.kolesnikovprod.ksetaorch.addons.coordination.AddonActionResult
import com.kolesnikovprod.ksetaorch.addons.coordination.AddonCoordinator
import com.kolesnikovprod.ksetaorch.addons.coordination.AddonUninstallRequest
import com.kolesnikovprod.ksetaorch.addons.registry.AddonInstallationState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistry
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryRefreshMode
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceFailureKind
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceStatus
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import com.kolesnikovprod.ksetaorch.addons.storage.contract.InstalledAddonRecord
import dev.openksenax.addons.contract.AddonId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Владелец состояния host-каталога и пользовательских addon-команд.
 *
 * @since 0.3
 */
class AddonCatalogViewModel internal constructor(
    private val registry: AddonRegistry,
    private val coordinator: AddonCoordinator,
    private val bannerRepository: AddonBannerRepository,
    private val installedRecords: StateFlow<Map<AddonId, InstalledAddonRecord>>,
) : ViewModel() {

    private val selectedAddonId = MutableStateFlow<AddonId?>(null)
    private val pendingInstallConfirmationId =
        MutableStateFlow<AddonId?>(null)
    private val actionMessage = MutableStateFlow<String?>(null)
    private val installStates =
        MutableStateFlow<Map<AddonId, AddonInstallUiState>>(emptyMap())
    private val bannerStates =
        MutableStateFlow<Map<AddonId, AddonBannerUiState>>(emptyMap())
    private val checkingUpdateIds =
        MutableStateFlow<Set<AddonId>>(emptySet())
    private val updateMessages =
        MutableStateFlow<Map<AddonId, String>>(emptyMap())
    private val infoAddonId = MutableStateFlow<AddonId?>(null)
    private val pendingUninstallIds =
        MutableStateFlow<Set<AddonId>>(emptySet())
    private val hiddenAvailableAddonIds =
        MutableStateFlow<Set<AddonId>>(emptySet())
    private val bannerJobs = mutableMapOf<AddonId, Job>()
    private var bannerRequests = emptyMap<AddonId, BannerLoadRequest>()
    private val installJobs = mutableMapOf<AddonId, Job>()
    private val updateJobs = mutableMapOf<AddonId, Job>()
    private val updateMessageExpiryJobs =
        mutableMapOf<AddonId, Job>()
    private val pendingUninstallRequests =
        mutableMapOf<AddonId, AddonUninstallRequest>()
    private val mutableEffects =
        Channel<AddonCatalogEffect>(capacity = Channel.BUFFERED)
    private var manualRefreshJob: Job? = null
    private var resumeRefreshJob: Job? = null

    internal val effects = mutableEffects.receiveAsFlow()

    private val unavailableAddonVisibility = combine(
        hiddenAvailableAddonIds,
        pendingUninstallIds,
    ) { hiddenIds, pendingIds ->
        hiddenIds + pendingIds
    }

    private val registryMappingState = combine(
        registry.state,
        unavailableAddonVisibility,
        installedRecords,
    ) { registryState, hiddenIds, records ->
        RegistryMappingInput(
            registryState = registryState,
            hiddenAvailableAddonIds = hiddenIds,
            installedRecords = records,
        )
    }

    private val primaryState = combine(
        registryMappingState,
        selectedAddonId,
        pendingInstallConfirmationId,
        actionMessage,
        infoAddonId,
    ) { registryInput, selectedId, confirmationId, message, infoId ->
        PrimaryMappingInput(
            registryState = registryInput.registryState,
            selectedAddonId = selectedId,
            pendingInstallConfirmationId = confirmationId,
            actionMessage = message,
            infoOverlay = registryInput.registryState.addons
                .firstOrNull { it.addonId == infoId }
                ?.let { it.toInfoUiModel(registryInput.installedRecords[it.addonId]) },
            hiddenAvailableAddonIds =
                registryInput.hiddenAvailableAddonIds,
            installedRecords = registryInput.installedRecords,
        )
    }

    private val transientState = combine(
        installStates,
        bannerStates,
        checkingUpdateIds,
        updateMessages,
    ) { installs, banners, checkingIds, messages ->
        TransientMappingInput(
            installStates = installs,
            bannerStates = banners,
            checkingUpdateIds = checkingIds,
            updateMessages = messages,
        )
    }

    internal val uiState: StateFlow<AddonCatalogUiState> = combine(
        primaryState,
        transientState,
    ) { primary, transient ->
        AddonUiMapper.map(
            registryState = primary.registryState,
            selectedAddonId = primary.selectedAddonId,
            pendingInstallConfirmationId =
                primary.pendingInstallConfirmationId,
            actionMessage = primary.actionMessage,
            installStates = transient.installStates,
            bannerStates = transient.bannerStates,
            checkingUpdateIds = transient.checkingUpdateIds,
            updateMessages = transient.updateMessages,
            infoOverlay = primary.infoOverlay,
            hiddenAvailableAddonIds =
                primary.hiddenAvailableAddonIds,
            installedRecords = primary.installedRecords,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AddonUiMapper.map(
            registryState = registry.state.value,
            selectedAddonId = null,
            pendingInstallConfirmationId = null,
            actionMessage = null,
        ),
    )

    init {
        viewModelScope.launch {
            combine(registry.state, installedRecords, ::Pair).collect { (state, records) ->
                if (!state.isInitialized || state.isRefreshing) return@collect
                syncBannerArtifacts(state, records)
                clearMissingSelection(state)
                clearMissingInfoOverlay(state)
                clearMissingInstallConfirmation(state)
            }
        }
    }

    /**
     * Получает свежий каталог. Кнопка не публикует глобальный verdict
     * актуальности: он принадлежит отдельной команде конкретного аддона.
     *
     * @since 0.3
     */
    internal fun refresh() {
        if (manualRefreshJob?.isActive == true) return
        pendingInstallConfirmationId.value = null
        hiddenAvailableAddonIds.value = emptySet()
        clearFailedInstalls()
        clearUnavailableBanners()
        manualRefreshJob = refreshRegistry(
            mode = AddonRegistryRefreshMode.FORCE_REMOTE,
        )
    }

    /**
     * Сверяет PackageManager после возврата пользователя в OKx.
     *
     * @since 0.3
     */
    internal fun onHostResumed() {
        if (!registry.state.value.isInitialized ||
            pendingUninstallIds.value.isNotEmpty() ||
            resumeRefreshJob?.isActive == true
        ) return
        resumeRefreshJob = refreshRegistry(AddonRegistryRefreshMode.CACHE_ONLY)
    }

    private fun refreshRegistry(
        mode: AddonRegistryRefreshMode,
    ): Job {
        return viewModelScope.launch {
            val userRequested = mode == AddonRegistryRefreshMode.FORCE_REMOTE
            if (userRequested) actionMessage.value = null
            try {
                val state = registry.refresh(mode)
                if (userRequested) {
                    actionMessage.value = state.catalogStatus.refreshError()
                    syncBannerArtifacts(state, installedRecords.value)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                if (userRequested) actionMessage.value = "Не удалось обновить каталог аддонов"
            }
        }
    }

    private fun clearFailedInstalls() {
        installStates.update { states ->
            states.filterValues { state ->
                state !is AddonInstallUiState.Failed
            }
        }
    }

    private fun clearUnavailableBanners(addonId: AddonId? = null) {
        bannerStates.update { states ->
            states.filter { (candidateId, state) ->
                state !is AddonBannerUiState.Unavailable ||
                    (addonId != null && candidateId != addonId)
            }
        }
    }

    private fun clearMissingSelection(state: AddonRegistryState) {
        val selected = selectedAddonId.value ?: return
        if (
            state.addons.none { addon ->
                addon.addonId == selected && addon.isInstalled
            }
        ) {
            selectedAddonId.value = null
        }
    }

    private fun clearMissingInstallConfirmation(
        state: AddonRegistryState,
    ) {
        val pending = pendingInstallConfirmationId.value ?: return
        if (
            state.addons.none { addon ->
                addon.addonId == pending && !addon.isInstalled
            }
        ) {
            pendingInstallConfirmationId.value = null
        }
    }

    private fun syncBannerArtifacts(
        registryState: AddonRegistryState,
        records: Map<AddonId, InstalledAddonRecord>,
    ) {
        val requests = registryState.addons.mapNotNull { addon ->
            val record = addon.matchingInstalledRecord(records[addon.addonId])
            if (addon.isInstalled && record == null) return@mapNotNull null
            addon.bannerRequest(record)?.let { addon.addonId to it }
        }.toMap()

        val changedIds = bannerRequests.keys.filter { bannerRequests[it] != requests[it] }
        changedIds.forEach { addonId -> bannerJobs.remove(addonId)?.cancel() }
        bannerStates.update { it - changedIds.toSet() }
        bannerRequests = requests

        for ((addonId, request) in requests) {
            if (addonId !in bannerStates.value) loadBanner(addonId, request)
        }
    }

    private fun loadBanner(
        addonId: AddonId,
        request: BannerLoadRequest,
    ) {
        bannerStates.update { current ->
            current + (addonId to AddonBannerUiState.Loading(request.expectedSha256))
        }

        lateinit var loadingJob: Job
        loadingJob = viewModelScope.launch(
            start = CoroutineStart.LAZY,
        ) {
            val unavailable = AddonBannerUiState.Unavailable(request.expectedSha256)
            try {
                val bannerState = try {
                    when (
                        val result = bannerRepository.load(
                            addonId = addonId,
                            packageName = request.packageName,
                            isInstalled = request.isInstalled,
                            bannerUrl = request.bannerUrl,
                            expectedSha256 = request.expectedSha256,
                        )
                    ) {
                        is AddonBannerLoadResult.Ready ->
                            AddonBannerUiState.Ready(request.expectedSha256, result.bitmap)
                        is AddonBannerLoadResult.Failed -> unavailable
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    unavailable
                }
                if (bannerJobs[addonId] === loadingJob) {
                    bannerStates.update { it + (addonId to bannerState) }
                }
            } finally {
                if (bannerJobs[addonId] === loadingJob) {
                    bannerJobs.remove(addonId)
                    if (bannerStates.value[addonId] is AddonBannerUiState.Loading) {
                        bannerStates.update { it + (addonId to unavailable) }
                    }
                }
            }
        }
        bannerJobs[addonId] = loadingJob
        loadingJob.start()
    }

    internal fun selectAddon(addonId: AddonId) {
        pendingInstallConfirmationId.value = null
        val addon = registry.find(addonId)
        if (addon?.isInstalled != true) return
        selectedAddonId.value = if (
            selectedAddonId.value == addonId
        ) {
            null
        } else {
            addonId
        }
    }

    internal fun closeManagement() {
        selectedAddonId.value = null
        pendingInstallConfirmationId.value = null
        infoAddonId.value = null
        actionMessage.value = null
    }

    /**
     * Закрывает ленивое подтверждение установки при нажатии вне карточки.
     *
     * @since 0.3
     */
    internal fun dismissInstallConfirmation() {
        pendingInstallConfirmationId.value = null
    }

    internal fun openAddon(addonId: AddonId) {
        execute { coordinator.open(addonId) }
    }

    internal fun uninstall(addonId: AddonId) {
        if (registry.find(addonId)?.isInstalled != true) return
        if (pendingUninstallIds.value.isNotEmpty() || addonId in installJobs) return

        pendingUninstallIds.update { ids -> ids + addonId }
        viewModelScope.launch {
            try {
                val result = coordinator.requestUninstall(addonId)
                if (
                    result !is
                    AddonActionResult
                        .UninstallationConfirmationRequired
                ) {
                    pendingUninstallIds.update { ids ->
                        ids - addonId
                    }
                }
                handle(result)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                pendingUninstallIds.update { ids ->
                    ids - addonId
                }
                actionMessage.value = "Удаление аддона не выполнено"
            }
        }
    }

    /**
     * Завершает uninstall-транзакцию после возврата Android system UI.
     *
     * Host-owned файлы удаляются только после независимой проверки, что
     * package действительно исчез из PackageManager.
     *
     * @since 0.3
     */
    internal fun onUninstallSystemUiResult(
        addonId: AddonId,
        succeeded: Boolean,
    ) {
        val request = pendingUninstallRequests.remove(addonId)
        if (request == null) {
            // Activity results may outlive the ViewModel after process recreation.
            onHostResumed()
            return
        }

        if (!succeeded) {
            pendingUninstallIds.update { ids -> ids - addonId }
            actionMessage.value = null
            refreshRegistry(
                mode = AddonRegistryRefreshMode.CACHE_ONLY,
            )
            return
        }

        viewModelScope.launch {
            try {
                when (
                    val result =
                        coordinator.completeUninstall(request)
                ) {
                    is AddonActionResult.AddonUninstalled -> {
                        clearAddonTransientState(result.addonId)
                        pendingUninstallIds.update { ids ->
                            ids - result.addonId
                        }
                        hiddenAvailableAddonIds.update { ids ->
                            ids + result.addonId
                        }
                        if (
                            selectedAddonId.value ==
                            result.addonId
                        ) {
                            selectedAddonId.value = null
                        }
                        if (
                            infoAddonId.value == result.addonId
                        ) {
                            infoAddonId.value = null
                        }
                        actionMessage.value = null
                    }

                    else -> {
                        pendingUninstallIds.update { ids ->
                            ids - addonId
                        }
                        handle(result)
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                pendingUninstallIds.update { ids -> ids - addonId }
                actionMessage.value = "Удаление аддона не завершено"
            }
        }
    }

    private fun clearAddonTransientState(addonId: AddonId) {
        bannerJobs.remove(addonId)?.cancel()
        installJobs.remove(addonId)?.cancel()
        updateJobs.remove(addonId)?.cancel()
        updateMessageExpiryJobs.remove(addonId)?.cancel()
        bannerStates.update { states -> states - addonId }
        installStates.update { states -> states - addonId }
        checkingUpdateIds.update { ids -> ids - addonId }
        updateMessages.update { messages -> messages - addonId }
        if (pendingInstallConfirmationId.value == addonId) {
            pendingInstallConfirmationId.value = null
        }
    }

    internal fun onUninstallSystemUiLaunchFailed(
        addonId: AddonId,
    ) {
        if (pendingUninstallRequests.remove(addonId) == null) return
        pendingUninstallIds.update { ids -> ids - addonId }
        actionMessage.value = "Не удалось открыть системное удаление APK"
    }

    internal fun onInstallSettingsLaunchFailed() {
        actionMessage.value = "Не удалось открыть настройки установки APK"
    }

    /**
     * Первый вызов вооружает карточку, второй начинает download.
     * Нажатие во время активной загрузки отменяет только эту установку.
     *
     * @since 0.3
     */
    internal fun install(addonId: AddonId) {
        installJobs[addonId]?.let { job ->
            job.cancel(CancellationException("Cancelled by user"))
            return
        }

        val addon = uiState.value.cards.firstOrNull { it.addonId == addonId } ?: return
        if (!addon.canInstall || addonId in pendingUninstallIds.value) return
        if (!addon.isInstalled && pendingInstallConfirmationId.value != addonId) {
            pendingInstallConfirmationId.value = addonId
            actionMessage.value = null
            return
        }

        pendingInstallConfirmationId.value = null
        startInstall(addonId)
    }

    private fun startInstall(addonId: AddonId) {
        val connectionMonitor = AddonInstallConnectionMonitor()
        lateinit var installJob: Job
        installJob = viewModelScope.launch(
            start = CoroutineStart.LAZY,
        ) {
            actionMessage.value = null
            fun publishProgress() {
                if (installJobs[addonId] === installJob && installJob.isActive) {
                    installStates.update { it + (addonId to connectionMonitor.snapshot()) }
                }
            }
            publishProgress()
            try {
                val result = coroutineScope {
                    val progressChanges = Channel<Unit>(Channel.CONFLATED)
                    val publisher = launch {
                        for (event in progressChanges) publishProgress()
                    }
                    val connectionPoll = launch {
                        while (true) {
                            delay(INSTALL_CONNECTION_POLL_MILLIS)
                            publishProgress()
                        }
                    }
                    try {
                        coordinator.requestInstall(addonId) { progress ->
                            connectionMonitor.update(progress)
                            progressChanges.trySend(Unit)
                        }
                    } finally {
                        publisher.cancel()
                        connectionPoll.cancel()
                    }
                }
                if (
                    result is AddonActionResult.Failed &&
                    result.reason ==
                    AddonActionFailure.NETWORK_UNAVAILABLE
                ) {
                    installStates.update { current ->
                        current + (
                            addonId to AddonInstallUiState.Failed(
                                AddonInstallFailureUiReason.NO_INTERNET,
                            )
                            )
                    }
                    actionMessage.value = null
                } else {
                    handle(result)
                }
            } catch (cancellation: CancellationException) {
                if (installJobs[addonId] === installJob) {
                    actionMessage.value = "Загрузка аддона отменена"
                }
                throw cancellation
            } catch (_: Exception) {
                actionMessage.value = "Установка аддона не выполнена"
            } finally {
                if (installJobs[addonId] === installJob) {
                    installJobs.remove(addonId)
                    installStates.update { current ->
                        if (
                            current[addonId] is
                            AddonInstallUiState.Failed
                        ) {
                            current
                        } else {
                            current - addonId
                        }
                    }
                }
            }
        }
        installJobs[addonId] = installJob
        installJob.start()
    }

    internal fun checkForUpdates(addonId: AddonId) {
        if (registry.find(addonId)?.isInstalled != true) return
        if (updateJobs[addonId]?.isActive == true) return

        lateinit var updateJob: Job
        updateJob = viewModelScope.launch(
            start = CoroutineStart.LAZY,
        ) {
            checkingUpdateIds.update { ids -> ids + addonId }
            updateMessageExpiryJobs.remove(addonId)?.cancel()
            updateMessages.update { messages -> messages - addonId }
            clearUnavailableBanners(addonId)
            try {
                val state = registry.refresh(
                    AddonRegistryRefreshMode.FORCE_REMOTE,
                )
                val message = if (
                    state.catalogStatus !=
                    AddonRegistrySourceStatus.Fresh
                ) {
                    state.catalogStatus.refreshError()
                } else {
                    state.addons
                        .firstOrNull { addon ->
                            addon.addonId == addonId
                        }
                        ?.installation
                        .toUpdateMessage()
                }
                showTemporaryUpdateMessage(
                    addonId = addonId,
                    message = message ?: "Аддон отсутствует в каталоге",
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                showTemporaryUpdateMessage(
                    addonId = addonId,
                    message = "Проверка обновлений не выполнена",
                )
            } finally {
                checkingUpdateIds.update { ids -> ids - addonId }
                if (updateJobs[addonId] === updateJob) {
                    updateJobs.remove(addonId)
                }
            }
        }
        updateJobs[addonId] = updateJob
        updateJob.start()
    }

    internal fun showInfo(addonId: AddonId) {
        if (registry.find(addonId)?.isInstalled == true) infoAddonId.value = addonId
    }

    internal fun dismissInfo() {
        infoAddonId.value = null
    }

    private fun clearMissingInfoOverlay(
        state: AddonRegistryState,
    ) {
        val addonId = infoAddonId.value ?: return
        if (
            state.addons.none { addon ->
                addon.addonId == addonId &&
                    addon.isInstalled
            }
        ) {
            infoAddonId.value = null
        }
    }

    private fun showTemporaryUpdateMessage(
        addonId: AddonId,
        message: String,
    ) {
        updateMessageExpiryJobs.remove(addonId)?.cancel()
        updateMessages.update { messages ->
            messages + (addonId to message)
        }

        lateinit var expiryJob: Job
        expiryJob = viewModelScope.launch(
            start = CoroutineStart.LAZY,
        ) {
            delay(UPDATE_MESSAGE_VISIBLE_MILLIS)
            updateMessages.update { messages ->
                if (messages[addonId] == message) {
                    messages - addonId
                } else {
                    messages
                }
            }
            if (updateMessageExpiryJobs[addonId] === expiryJob) {
                updateMessageExpiryJobs.remove(addonId)
            }
        }
        updateMessageExpiryJobs[addonId] = expiryJob
        expiryJob.start()
    }

    private fun execute(command: suspend () -> AddonActionResult) {
        viewModelScope.launch {
            try {
                handle(command())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                actionMessage.value = "Команда аддона не выполнена"
            }
        }
    }

    private fun handle(result: AddonActionResult) {
        when (result) {
            AddonActionResult.InstallationUiOpened ->
                actionMessage.value =
                    "APK проверен. Завершите установку в окне Android"

            is AddonActionResult
                .UninstallationConfirmationRequired -> {
                val request = result.request
                pendingUninstallRequests[request.addonId] = request
                val accepted = mutableEffects.trySend(
                    AddonCatalogEffect.ConfirmAddonUninstall(
                        addonId = request.addonId,
                        intent = request.confirmationIntent,
                    ),
                ).isSuccess
                if (accepted) {
                    actionMessage.value =
                        "Подтвердите полное удаление в окне Android"
                } else {
                    pendingUninstallRequests.remove(request.addonId)
                    pendingUninstallIds.update { ids ->
                        ids - request.addonId
                    }
                    actionMessage.value =
                        "Не удалось открыть системное удаление APK"
                }
            }

            is AddonActionResult.AddonUninstalled ->
                actionMessage.value = null

            AddonActionResult.AddonUiOpened ->
                actionMessage.value = null

            is AddonActionResult.RuntimeStatusReceived ->
                actionMessage.value = null

            is AddonActionResult.RuntimeStateChanged ->
                actionMessage.value = null

            is AddonActionResult.UnknownSourcesPermissionRequired -> {
                val accepted = mutableEffects.trySend(
                    AddonCatalogEffect.OpenAndroidIntent(
                        result.settingsIntent,
                    ),
                ).isSuccess
                actionMessage.value = if (accepted) {
                    "Разрешите OpenKsenax устанавливать addon APK"
                } else {
                    "Не удалось открыть настройки установки APK"
                }
            }

            is AddonActionResult.Failed -> {
                actionMessage.value = when (result.reason) {
                    AddonActionFailure.ADDON_NOT_FOUND,
                    AddonActionFailure.CATALOG_ENTRY_MISSING -> "Аддон отсутствует в каталоге"
                    AddonActionFailure.ADDON_NOT_INSTALLED -> "Аддон не установлен"
                    AddonActionFailure.ADDON_NOT_TRUSTED -> "Подпись аддона не подтверждена"
                    AddonActionFailure.ADDON_INCOMPATIBLE -> "Аддон несовместим с этим OpenKsenax"
                    AddonActionFailure.REGISTRY_SOURCE_UNAVAILABLE -> "Актуальный каталог недоступен"
                    AddonActionFailure.APK_FILE_MISSING -> "Скачанный APK недоступен"
                    AddonActionFailure.CONNECTION_FAILED,
                    AddonActionFailure.REMOTE_COMMAND_FAILED -> "Не удалось связаться с аддоном"
                    AddonActionFailure.UI_ENTRY_POINT_UNAVAILABLE -> "У аддона нет доступного экрана"
                    AddonActionFailure.INSTALLER_FAILED -> "Не удалось открыть установщик Android"
                    AddonActionFailure.ADDON_STILL_INSTALLED -> "Android ещё не подтвердил удаление"
                    AddonActionFailure.ADDON_ALREADY_CURRENT -> "Уже установлена эта или более новая версия"
                    AddonActionFailure.OPERATION_IN_PROGRESS -> "Операция с аддоном уже выполняется"
                    AddonActionFailure.NETWORK_UNAVAILABLE -> "Нет подключения к интернету"
                    AddonActionFailure.DOWNLOAD_FAILED -> "Не удалось скачать APK"
                    AddonActionFailure.APK_VERIFICATION_FAILED -> "APK не прошёл проверку"
                    AddonActionFailure.VERIFIED_APK_MISMATCH -> "APK больше не соответствует каталогу. Обновите каталог"
                }
            }
        }
    }

    /**
     * Фабрика process-owned dependency graph приложения.
     *
     * @since 0.3
     */
    internal class Factory(
        private val registry: AddonRegistry,
        private val coordinator: AddonCoordinator,
        private val bannerRepository: AddonBannerRepository,
        private val installedRecords: StateFlow<Map<AddonId, InstalledAddonRecord>>,
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(
                modelClass.isAssignableFrom(
                    AddonCatalogViewModel::class.java,
                ),
            ) {
                "Unsupported ViewModel: ${modelClass.name}"
            }
            return AddonCatalogViewModel(
                registry = registry,
                coordinator = coordinator,
                bannerRepository = bannerRepository,
                installedRecords = installedRecords,
            ) as T
        }
    }
}

private fun AddonInstallationState?.toUpdateMessage(): String {
    return when (this) {
        is AddonInstallationState.UpdateAvailable ->
            "Доступно обновление $availableVersionName"

        is AddonInstallationState.Installed ->
            "Установлена актуальная версия"

        is AddonInstallationState.InstalledNewerThanCatalog ->
            "Установлена версия новее каталога"

        AddonInstallationState.NotInstalled ->
            "Аддон больше не установлен"

        AddonInstallationState.Unknown,
        null,
        -> "Не удалось определить установленную версию"
    }
}

internal fun AddonRegistrySourceStatus.refreshError(): String? {
    val failureKind = when (this) {
        is AddonRegistrySourceStatus.Stale -> failureKind
        is AddonRegistrySourceStatus.Unavailable -> failureKind
        AddonRegistrySourceStatus.Fresh -> return null
        AddonRegistrySourceStatus.NotLoaded -> null
    }
    return when (failureKind) {
        AddonRegistrySourceFailureKind.NETWORK_UNAVAILABLE ->
            "Нет подключения к интернету. Каталог обновить не удалось"
        AddonRegistrySourceFailureKind.REMOTE_NOT_CONFIGURED ->
            "Сетевой каталог аддонов не настроен"
        else -> "Не удалось получить свежий каталог аддонов"
    }
}
private data class PrimaryMappingInput(
    val registryState: AddonRegistryState,
    val selectedAddonId: AddonId?,
    val pendingInstallConfirmationId: AddonId?,
    val actionMessage: String?,
    val infoOverlay: AddonInfoUiModel?,
    val hiddenAvailableAddonIds: Set<AddonId>,
    val installedRecords: Map<AddonId, InstalledAddonRecord>,
)

private data class RegistryMappingInput(
    val registryState: AddonRegistryState,
    val hiddenAvailableAddonIds: Set<AddonId>,
    val installedRecords: Map<AddonId, InstalledAddonRecord>,
)

private data class TransientMappingInput(
    val installStates: Map<AddonId, AddonInstallUiState>,
    val bannerStates: Map<AddonId, AddonBannerUiState>,
    val checkingUpdateIds: Set<AddonId>,
    val updateMessages: Map<AddonId, String>,
)

private const val UPDATE_MESSAGE_VISIBLE_MILLIS = 3_000L
private const val INSTALL_CONNECTION_POLL_MILLIS = 1_000L

/**
 * Одноразовый Android UI-effect coordination-контура.
 *
 * @since 0.3
 */
internal sealed interface AddonCatalogEffect {
    data class OpenAndroidIntent(val intent: Intent) : AddonCatalogEffect

    data class ConfirmAddonUninstall(
        val addonId: AddonId,
        val intent: Intent,
    ) : AddonCatalogEffect
}
