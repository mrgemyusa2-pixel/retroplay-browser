package com.retroplay.engine.air

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/**
 * Adobe AIR Runtime handler (https://airsdk.harman.com/).
 * Adobe AIR apps on Android are packaged as standalone APKs (using HARMAN AIR SDK)
 * or historically targeted the shared com.adobe.air runtime.
 * Desktop .air installers cannot execute inside Android WebView or Ruffle.
 */
sealed class AirAvailabilityStatus {
    data class InstalledRuntimeFound(val packageName: String) : AirAvailabilityStatus()
    data object NotInstalledOrUnsupported : AirAvailabilityStatus()
}

interface AirRuntimeHandler {
    fun checkRuntimeAvailability(context: Context): AirAvailabilityStatus
    fun buildGuidanceMessage(status: AirAvailabilityStatus, detectedUrl: String? = null): String
    fun tryOpenExternalAirUri(context: Context, uriString: String): Boolean
}

class AndroidAirRuntimeHandler : AirRuntimeHandler {

    override fun checkRuntimeAvailability(context: Context): AirAvailabilityStatus {
        val pm = context.packageManager
        val knownPackages = listOf("com.adobe.air")
        for (pkg in knownPackages) {
            if (isPackageInstalled(pm, pkg)) {
                return AirAvailabilityStatus.InstalledRuntimeFound(pkg)
            }
        }
        return AirAvailabilityStatus.NotInstalledOrUnsupported
    }

    override fun buildGuidanceMessage(
        status: AirAvailabilityStatus,
        detectedUrl: String?
    ): String {
        val urlNote = if (!detectedUrl.isNullOrBlank()) {
            "الرابط المكتشف: $detectedUrl\n\n"
        } else {
            ""
        }
        return when (status) {
            is AirAvailabilityStatus.InstalledRuntimeFound -> {
                "${urlNote}تم رصد بيئة Adobe AIR على الجهاز (${status.packageName}).\n\n" +
                    "ملاحظة: ألعاب Adobe AIR تعمل كتطبيقات Android مستقلة ولا تعمل داخل متصفح WebView أو محاكي Ruffle. " +
                    "إذا كان لديك تطبيق Android متوافق مع AIR (مبني عبر HARMAN AIR SDK)، يمكنك تشغيله مباشرة كتطبيق منفصل."
            }
            AirAvailabilityStatus.NotInstalledOrUnsupported -> {
                "${urlNote}بيئة Adobe AIR غير مثبتة على الجهاز.\n\n" +
                    "توضيح تقني: ملفات .air المخصصة لسطح المكتب لا يمكن تشغيلها مباشرة داخل Android WebView أو Ruffle. " +
                    "لتشغيل ألعاب AIR على Android الحديث (ARM64)، يجب أن تكون اللعبة مُحزمة كتطبيق Android مستقل عبر HARMAN AIR SDK."
            }
        }
    }

    override fun tryOpenExternalAirUri(context: Context, uriString: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
