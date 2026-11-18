package com.kolesnikovprod.ksetaorch.addons.discovery

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.security.MessageDigest

/**
 * Android-данные установки, к которой относится verdict discovery.
 *
 * @since 0.4
 */
data class AddonPackageIdentity(
    val packageName: String,
    val uid: Int,
    val versionCode: Long,
    val firstInstallTimeEpochMillis: Long,
    val lastUpdateTimeEpochMillis: Long,
    val signingCertificateSha256: Set<String>,
)

/**
 * Повторно проверяет идентичность установленного addon APK перед предоставлением
 * чувствительного доступа к management- или model-provider API.
 *
 * Проверка должна выполняться непосредственно перед использованием ранее
 * обнаруженного аддона, поскольку пакет мог быть удалён, переустановлен,
 * обновлён или заменён после discovery-прохода.
 *
 * Verdict применяется только к тому же установленному экземпляру APK.
 * Пакет с shared UID не может подтвердить отдельную Binder-идентичность.
 *
 * Реализация может выполнять PackageManager IO и не должна вызываться
 * с главного потока.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
fun interface AddonPackageIdentityVerifier {

    /**
     * Проверяет соответствие текущей идентичности установленного пакета
     * ранее зафиксированным данным обнаружением.
     *
     * @param expected Пакетная идентичность на момент discovery.
     * @return `true`, если установленный экземпляр APK совпадает.
     *
     * @since 0.4
     */
    fun matches(expected: AddonPackageIdentity): Boolean
}

/**
 * Android-реализация живой проверки идентичности addon APK через
 * [PackageManager].
 *
 * Повторно читает актуальные пакетные метаданные и signing information,
 * нормализует SHA-256 fingerprints и сравнивает их с данными, сохранёнными
 * во время обнаружения.
 *
 * Любая невозможность надёжно подтвердить идентичность приводит к `false`.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
class PackageManagerAddonIdentityVerifier(
    private val packageManager: PackageManager,
) : AddonPackageIdentityVerifier {

    override fun matches(expected: AddonPackageIdentity): Boolean {
        return try {
            val current = packageManager.readAddonPackageInfo(expected.packageName)
            current.sharedUserId.isNullOrEmpty() &&
                current.signingInfo?.hasMultipleSigners() == false &&
                current.addonPackageIdentity() == expected
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }
}

/**
 * Читает [PackageInfo] addon APK вместе с signing information,
 * используя совместимый API для текущей версии Android.
 *
 * @since 0.3
 */
internal fun PackageManager.readAddonPackageInfo(
    packageName: String,
    additionalFlags: Int = 0,
): PackageInfo {
    val flags = PackageManager.GET_SIGNING_CERTIFICATES or additionalFlags

    // скрывается различие версий Android API, поскольку
    // 13+: появляются типизированные флаги
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getPackageInfo(
            packageName,
            PackageManager.PackageInfoFlags.of(flags.toLong()),
        )
    } else {
        // старый путь через обычный Int
        @Suppress("DEPRECATION")
        getPackageInfo(packageName, flags)
    }
}

internal fun PackageInfo.addonPackageIdentity(): AddonPackageIdentity? {
    val app = applicationInfo ?: return null
    return AddonPackageIdentity(
        packageName = packageName,
        uid = app.uid,
        versionCode = PackageInfoCompat.getLongVersionCode(this),
        firstInstallTimeEpochMillis = firstInstallTime,
        lastUpdateTimeEpochMillis = lastUpdateTime,
        signingCertificateSha256 = addonSigningCertificateSha256(),
    )
}

/**
 * Возвращает канонические SHA-256 fingerprints signing certificates APK.
 *
 * Для package с несколькими текущими signer-ами используются
 * [android.content.pm.SigningInfo.getApkContentsSigners]. Для package
 * с одним signer-ом используется signing history, чтобы учитывать
 * поддерживаемую Android ротацию ключей.
 *
 * Fingerprints возвращаются в верхнем регистре без разделителей.
 *
 * @since 0.3
 */
internal fun PackageInfo.addonSigningCertificateSha256(): Set<String> {
    val packageSigningInfo = signingInfo ?: return emptySet()
    val signatures: Array<out Signature> =
        if (packageSigningInfo.hasMultipleSigners()) {
            packageSigningInfo.apkContentsSigners
        } else {
            packageSigningInfo.signingCertificateHistory
        }

    val digest = MessageDigest.getInstance("SHA-256")
    return signatures.orEmpty().mapTo(mutableSetOf()) { signature ->
        digest.digest(signature.toByteArray()).toHexString(HexFormat.UpperCase)
    }
}
