package com.example.ai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.view.KeyEvent

data class DeviceDiagnostics(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val freeRamMb: Long,
    val totalRamMb: Long,
    val freeStorageGb: Float,
    val totalStorageGb: Float,
    val torchAvailable: Boolean,
)

/**
 * Real Android hardware and system control utilities:
 * - Camera2 flashlight/torch toggle
 * - Media playback keys (Play/Pause, Next, Previous)
 * - Live device diagnostics (battery, temperature, RAM, storage)
 */
object DeviceController {
    @Volatile
    var isTorchOn: Boolean = false
        private set

    private fun findTorchCameraId(context: Context): String? {
        val cm = context.getSystemService(CameraManager::class.java) ?: return null
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun isTorchAvailable(context: Context): Boolean = findTorchCameraId(context) != null

    fun setTorch(context: Context, enabled: Boolean): Result<String> {
        val cm = context.getSystemService(CameraManager::class.java)
            ?: return Result.failure(IllegalStateException("Camera service unavailable."))
        val camId = findTorchCameraId(context)
            ?: return Result.failure(IllegalStateException("No flashlight available on this device."))
        return runCatching {
            cm.setTorchMode(camId, enabled)
            isTorchOn = enabled
            if (enabled) "Flashlight turned on." else "Flashlight turned off."
        }
    }

    fun toggleTorch(context: Context): Result<String> = setTorch(context, !isTorchOn)

    fun dispatchMediaKey(context: Context, keyCode: Int, label: String): Result<String> {
        val am = context.getSystemService(AudioManager::class.java)
            ?: return Result.failure(IllegalStateException("Audio service unavailable."))
        return runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            label
        }
    }

    fun playPauseMusic(context: Context): Result<String> =
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Toggled music playback.")

    fun nextTrack(context: Context): Result<String> =
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT, "Skipped to next track.")

    fun previousTrack(context: Context): Result<String> =
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Returned to previous track.")

    fun readDiagnostics(context: Context): DeviceDiagnostics {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryPct = if (level >= 0 && scale > 0) (level * 100f / scale).toInt() else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val actMgr = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        actMgr?.getMemoryInfo(memInfo)
        val freeRamMb = memInfo.availMem / (1024L * 1024L)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorageGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024f * 1024f * 1024f)
        val totalStorageGb = (stat.blockCountLong * stat.blockSizeLong) / (1024f * 1024f * 1024f)

        return DeviceDiagnostics(
            batteryPercent = batteryPct,
            isCharging = charging,
            batteryTempC = tempTenths / 10f,
            freeRamMb = freeRamMb,
            totalRamMb = totalRamMb,
            freeStorageGb = freeStorageGb,
            totalStorageGb = totalStorageGb,
            torchAvailable = isTorchAvailable(context),
        )
    }

    fun openSystemSettings(context: Context, action: String, label: String): Result<String> {
        return runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            "Opened $label."
        }
    }
}
