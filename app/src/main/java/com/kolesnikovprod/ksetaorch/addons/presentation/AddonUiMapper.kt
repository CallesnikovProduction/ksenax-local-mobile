package com.kolesnikovprod.ksetaorch.addons.presentation

import dev.openksenax.addons.contract.AddonId
import com.kolesnikovprod.ksetaorch.addons.registry.AddonCompatibility
import com.kolesnikovprod.ksetaorch.addons.registry.AddonInstallationState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonTrustState
import com.kolesnikovprod.ksetaorch.addons.registry.RegisteredAddon
import com.kolesnikovprod.ksetaorch.addons.storage.contract.InstalledAddonRecord
import java.util.Locale

/**
 * Единственное преобразование registry domain в текстовое UI-состояние.
 *
 * @since 0.3
 */
internal object AddonUiMapper {

    fun map(
        registryState: AddonRegistryState,
        selectedAddonId: AddonId?,
        pendingInstallConfirmationId: AddonId? = null,
        actionMessage: String?,
        installStates: Map<AddonId, AddonInstallUiState> = emptyMap(),
        bannerStates: Map<AddonId, AddonBannerUiState> = emptyMap(),
        checkingUpdateIds: Set<AddonId> = emptySet(),
        updateMessages: Map<AddonId, String> = emptyMap(),
        infoOverlay: AddonInfoUiModel? = null,
        hiddenAvailableAddonIds: Set<AddonId> = emptySet(),
        installedRecords: Map<AddonId, InstalledAddonRecord> = emptyMap(),
    ): AddonCatalogUiState {
        return AddonCatalogUiState(
            cards = registryState.addons
                .filterNot { addon ->
                    !addon.isInstalled &&
                        addon.addonId in hiddenAvailableAddonIds
                }
                .map { addon ->
                    addon.toCard(
                        installState = installStates[addon.addonId]
                            ?: AddonInstallUiState.Idle,
                        isInstallConfirmationVisible =
                            addon.addonId ==
                                pendingInstallConfirmationId,
                        bannerState = bannerStates[addon.addonId],
                        isCheckingUpdate =
                            addon.addonId in checkingUpdateIds,
                        updateMessage = updateMessages[addon.addonId],
                        localRecord = installedRecords[addon.addonId],
                    )
                },
            selectedAddonId = selectedAddonId,
            pendingInstallConfirmationId =
                pendingInstallConfirmationId,
            isRefreshing = registryState.isRefreshing,
            actionMessage = actionMessage,
            infoOverlay = infoOverlay,
        )
    }

    private fun RegisteredAddon.toCard(
        installState: AddonInstallUiState,
        isInstallConfirmationVisible: Boolean,
        bannerState: AddonBannerUiState?,
        isCheckingUpdate: Boolean,
        updateMessage: String?,
        localRecord: InstalledAddonRecord?,
    ): AddonCardUiModel {
        val published = catalogMetadata
        val installed = installedMetadata
        val record = matchingInstalledRecord(localRecord)
        val bannerSha256 = bannerRequest(record)?.expectedSha256
        return AddonCardUiModel(
            addonId = addonId,
            packageName = installed?.packageName
                ?: published?.packageName
                ?: addonId.value,
            title = published?.displayName
                ?: record?.displayName
                ?: displayName,
            description = published?.shortDescription
                ?: record?.shortDescription
                    ?.takeIf(String::isNotBlank)
                ?: "Установленный addon APK без доступного описания каталога.",
            versionLabel = when {
                installed != null -> installed.versionName?.let { "v$it" }
                    ?: "versionCode ${installed.versionCode}"
                published != null ->
                    "v${published.installArtifact.versionName}"
                else -> "версия неизвестна"
            },
            installationLabel = installation.toText(),
            trustLabel = trust.toText(),
            compatibilityLabel = compatibility.toText(),
            capabilityLabels = grantedHostCapabilities
                .map { capability -> capability.value }
                .sorted(),
            isInstalled = isInstalled,
            canOpen = canOpenUi,
            canInstall =
                catalogMetadata?.official == true &&
                    compatibility is AddonCompatibility.Compatible &&
                    (
                        installation is AddonInstallationState.NotInstalled ||
                            installation is
                            AddonInstallationState.UpdateAvailable
                    ) &&
                    installState is AddonInstallUiState.Idle,
            canManageRuntime = canBeManaged,
            canUninstall = isInstalled && installState !is AddonInstallUiState.Active,
            installState = installState,
            isInstallConfirmationVisible =
                isInstallConfirmationVisible,
            isCheckingUpdate = isCheckingUpdate,
            updateMessage = updateMessage,
            banner = bannerState
                ?.takeIf { state ->
                    state.sha256 == bannerSha256
                }
                ?: if (bannerSha256 != null && (!isInstalled || record != null)) {
                    AddonBannerUiState.Loading(bannerSha256)
                } else {
                    AddonBannerUiState.Unavailable(bannerSha256)
                },
        )
    }

    private fun AddonInstallationState.toText(): String = when (this) {
        AddonInstallationState.Unknown -> "Установка не проверена"
        AddonInstallationState.NotInstalled -> "Не установлен"
        is AddonInstallationState.Installed -> "Установлен"
        is AddonInstallationState.UpdateAvailable ->
            "Доступно обновление ${availableVersionName}"
        is AddonInstallationState.InstalledNewerThanCatalog ->
            "Установлена dev/beta-версия"
    }

    private fun AddonTrustState.toText(): String = when (this) {
        AddonTrustState.NotInstalled -> "Trust не применяется"
        AddonTrustState.CatalogUnavailable -> "Trust не доказан: нет каталога"
        AddonTrustState.TrustedOfficial -> "Официальная подпись подтверждена"
        AddonTrustState.CataloguedButNotOfficial -> "Неофициальная запись"
        AddonTrustState.UnlistedInstalled -> "APK отсутствует в каталоге"
        is AddonTrustState.SignatureMismatch -> "Подпись APK не совпадает"
    }

    private fun AddonCompatibility.toText(): String = when (this) {
        AddonCompatibility.Compatible -> "Совместим с этим OKx"
        is AddonCompatibility.Unknown ->
            "Совместимость не доказана: " +
                reason.name.lowercase(Locale.ROOT)
        is AddonCompatibility.Incompatible ->
            "Несовместим: ${reasons.size} проверок не пройдено"
    }

}

internal data class BannerLoadRequest(
    val packageName: String,
    val isInstalled: Boolean,
    val bannerUrl: String?,
    val expectedSha256: String,
)

internal fun RegisteredAddon.bannerRequest(
    record: InstalledAddonRecord?,
): BannerLoadRequest? {
    val published = catalogMetadata
    val packageName = installedMetadata?.packageName ?: published?.packageName ?: return null
    val artifact = published?.takeIf { it.packageName == packageName }?.bannerArtifact
    val sha256 = artifact?.sha256 ?: record?.bannerSha256 ?: return null
    return BannerLoadRequest(packageName, isInstalled, artifact?.url, sha256)
}

internal fun RegisteredAddon.matchingInstalledRecord(
    record: InstalledAddonRecord?,
): InstalledAddonRecord? {
    val installed = installedMetadata ?: return null
    return record?.takeIf {
        it.addonId == addonId.value &&
            it.packageName == installed.packageName &&
            it.versionCode == installed.versionCode &&
            (installed.lastUpdateTimeEpochMillis <= 0 ||
                it.lastUpdatedAtEpochMillis == installed.lastUpdateTimeEpochMillis)
    }
}

internal fun RegisteredAddon.toInfoUiModel(
    localRecord: InstalledAddonRecord?,
): AddonInfoUiModel? {
    val installed = installedMetadata ?: return null
    val published = catalogMetadata
    val record = matchingInstalledRecord(localRecord)
    return AddonInfoUiModel(
        addonId = addonId,
        title = published?.displayName ?: record?.displayName ?: displayName,
        packageName = installed.packageName,
        fullDescription = published?.fullDescription?.takeIf(String::isNotBlank)
            ?: published?.shortDescription ?: record?.fullDescription?.takeIf(String::isNotBlank)
            ?: record?.shortDescription.orEmpty(),
        versionLabel = installed.versionName?.let { "v$it (${installed.versionCode})" }
            ?: "versionCode ${installed.versionCode}",
        installedAtEpochMillis = installed.firstInstallTimeEpochMillis.takeIf { it > 0L }
            ?: record?.installedAtEpochMillis ?: 0L,
        lastUpdatedAtEpochMillis = installed.lastUpdateTimeEpochMillis.takeIf { it > 0L }
            ?: record?.lastUpdatedAtEpochMillis ?: 0L,
        requiredCapabilities = published?.requiredHostCapabilities?.map { it.value }?.sorted()
            ?: record?.requiredHostCapabilities.orEmpty(),
        repositoryUrl = published?.repositoryUrl ?: record?.repositoryUrl,
    )
}
