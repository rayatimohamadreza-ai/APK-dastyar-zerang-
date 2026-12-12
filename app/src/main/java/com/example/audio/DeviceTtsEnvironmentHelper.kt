package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.model.InstalledTtsEngine

data class DeviceTtsEnvironmentInfo(
  val manufacturer: String,
  val model: String,
  val deviceCodename: String,
  val androidRelease: String,
  val sdkInt: Int,
  val miuiVersionName: String,
  val isXiaomiOrMiui: Boolean,
  val isRedmiNote8: Boolean,
  val isMiui12: Boolean,
  val isIgnoringBatteryOptimizations: Boolean,
  val areNotificationsEnabled: Boolean,
  val hasGoogleTtsEngine: Boolean,
)

object DeviceTtsEnvironmentHelper {

  fun inspect(context: Context, installedEngines: List<InstalledTtsEngine>): DeviceTtsEnvironmentInfo {
    val manufacturer = Build.MANUFACTURER.orEmpty()
    val model = Build.MODEL.orEmpty()
    val device = Build.DEVICE.orEmpty()
    val miuiVersion = readMiuiVersionName()
    val classification =
      classifyDevice(
        manufacturer = manufacturer,
        model = model,
        deviceCodename = device,
        miuiVersionName = miuiVersion,
      )

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val batteryIgnored =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && powerManager != null) {
        runCatching { powerManager.isIgnoringBatteryOptimizations(context.packageName) }
          .getOrDefault(false)
      } else {
        true
      }

    val notificationsEnabled =
      runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
        .getOrDefault(true)

    val hasGoogleTts = installedEngines.any { it.packageName == GOOGLE_TTS_PACKAGE }

    return DeviceTtsEnvironmentInfo(
      manufacturer = manufacturer,
      model = model,
      deviceCodename = device,
      androidRelease = Build.VERSION.RELEASE.orEmpty(),
      sdkInt = Build.VERSION.SDK_INT,
      miuiVersionName = miuiVersion,
      isXiaomiOrMiui = classification.isXiaomiOrMiui,
      isRedmiNote8 = classification.isRedmiNote8,
      isMiui12 = classification.isMiui12,
      isIgnoringBatteryOptimizations = batteryIgnored,
      areNotificationsEnabled = notificationsEnabled,
      hasGoogleTtsEngine = hasGoogleTts,
    )
  }

  data class DeviceClassification(
    val isXiaomiOrMiui: Boolean,
    val isRedmiNote8: Boolean,
    val isMiui12: Boolean,
  )

  fun classifyDevice(
    manufacturer: String,
    model: String,
    deviceCodename: String,
    miuiVersionName: String,
  ): DeviceClassification {
    val mfgLower = manufacturer.lowercase()
    val modelLower = model.lowercase()
    val codenameLower = deviceCodename.lowercase()
    val miuiLower = miuiVersionName.lowercase()

    val isXiaomi =
      mfgLower.contains("xiaomi") ||
        mfgLower.contains("redmi") ||
        mfgLower.contains("poco") ||
        miuiLower.isNotBlank()

    val isRedmiNote8 =
      codenameLower == "ginkgo" ||
        codenameLower == "willow" ||
        codenameLower == "begonia" ||
        modelLower.contains("redmi note 8")

    val isMiui12 = miuiLower.contains("v12") || miuiLower.startsWith("12")

    return DeviceClassification(
      isXiaomiOrMiui = isXiaomi,
      isRedmiNote8 = isRedmiNote8,
      isMiui12 = isMiui12,
    )
  }

  @SuppressLint("PrivateApi")
  private fun readMiuiVersionName(): String {
    return runCatching {
        val spClass = Class.forName("android.os.SystemProperties")
        val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
        (getMethod.invoke(null, "ro.miui.ui.version.name", "") as? String).orEmpty().trim()
      }
      .getOrDefault("")
  }

  fun openBatteryOptimizationSettings(context: Context) {
    val batteryListIntent =
      Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(batteryListIntent) }
      .onFailure { openAppDetailsSettings(context) }
  }

  fun openAppNotificationSettings(context: Context) {
    val intent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
          putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.fromParts("package", context.packageName, null)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      }
    runCatching { context.startActivity(intent) }
      .onFailure { openAppDetailsSettings(context) }
  }

  fun openAppDetailsSettings(context: Context) {
    val detailsIntent =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(detailsIntent) }
  }

  private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
}
