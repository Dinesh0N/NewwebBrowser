package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import java.io.File

/**
 * Zero-dependency Android Biometric & Device Credential authentication helper.
 * Uses Android's native BiometricPrompt on API 28+ with PIN/Pattern/Password fallback.
 */
object BiometricHelper {

    fun isDeviceLockAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            if (bm != null) {
                val res = bm.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
                if (res == BiometricManager.BIOMETRIC_SUCCESS) return true
            }
        }
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isDeviceSecure == true
    }

    fun authenticate(
        activity: Activity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!isDeviceLockAvailable(activity)) {
            onError("Set up a fingerprint, face unlock, or screen lock in Android Settings first.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)

            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                    )
                }
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                else -> {
                    builder.setNegativeButton(
                        "Cancel",
                        activity.mainExecutor,
                    ) { _, _ -> onError("Authentication canceled") }
                }
            }

            val prompt = builder.build()
            val cancellationSignal = CancellationSignal()
            prompt.authenticate(
                cancellationSignal,
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString().orEmpty().ifBlank { "Authentication canceled" })
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt keeps listening for another attempt
                    }
                },
            )
        } else {
            onError("Biometric prompt requires Android 9 or newer")
        }
    }
}

/**
 * Manages app-private .mht web archives strictly confined to `filesDir/offline_pages/`.
 * Prevents path traversal so WebView never opens arbitrary `file://` paths.
 */
object OfflineArchiveHelper {
    private const val OFFLINE_DIR_NAME = "offline_pages"

    fun offlineDir(context: Context): File {
        return File(context.filesDir, OFFLINE_DIR_NAME).apply { mkdirs() }
    }

    fun createArchiveFile(context: Context, title: String): File {
        val safeTitle = title
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "page" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.mht"
        return File(offlineDir(context), fileName)
    }

    fun isTrustedOfflineArchive(context: Context, urlOrPath: String?): Boolean {
        return isTrustedArchivePath(offlineDir(context), urlOrPath)
    }

    fun isTrustedArchivePath(baseOfflineDir: File, urlOrPath: String?): Boolean {
        if (urlOrPath.isNullOrBlank()) return false
        val rawPath = when {
            urlOrPath.startsWith("file://", ignoreCase = true) -> {
                android.net.Uri.parse(urlOrPath).path ?: return false
            }
            else -> urlOrPath
        }
        if (!rawPath.lowercase().endsWith(".mht")) return false
        return runCatching {
            val baseCanonical = baseOfflineDir.canonicalPath
            val targetCanonical = File(rawPath).canonicalPath
            targetCanonical.startsWith(baseCanonical + File.separator)
        }.getOrDefault(false)
    }

    fun toFileUrl(filePath: String): String {
        return android.net.Uri.fromFile(File(filePath)).toString()
    }
}
