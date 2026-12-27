package com.qalamnotes.app.core.security

import android.content.Context
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.qalamnotes.app.core.storage.PreferencesManager
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class LockManager(private val prefs: PreferencesManager) {

    private val unlockedNoteIds = mutableSetOf<String>()

    fun isNoteUnlockedInSession(noteId: String): Boolean = unlockedNoteIds.contains(noteId)

    fun markNoteUnlocked(noteId: String) {
        unlockedNoteIds.add(noteId)
    }

    fun clearSessionUnlocks() {
        unlockedNoteIds.clear()
    }

    fun hasPinConfigured(): Boolean = !prefs.getPinHash().isNullOrEmpty()

    /**
     * Remaining brute-force cooldown in seconds (0 if unlocked for attempts).
     */
    fun remainingLockoutSeconds(): Int {
        val until = prefs.getPinLockoutUntilMs()
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    fun setPin(pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashPinPbkdf2(pin, saltBytes)
        prefs.savePin(salt, hash, version = 2)
    }

    /**
     * Verify PIN with constant-time comparison and brute-force rate limiting
     * (30s cooldown after 5 consecutive failed attempts).
     */
    fun verifyPin(pin: String): Boolean {
        if (remainingLockoutSeconds() > 0) return false
        val salt = prefs.getPinSalt() ?: return false
        val savedHash = prefs.getPinHash() ?: return false
        val version = prefs.getPinVersion()

        val computed = if (version >= 2) {
            val saltBytes = runCatching { Base64.decode(salt, Base64.NO_WRAP) }.getOrNull() ?: return false
            hashPinPbkdf2(pin, saltBytes)
        } else {
            hashPinLegacySha256(pin, salt)
        }

        val ok = constantTimeEquals(computed, savedHash)
        if (ok) {
            prefs.setPinFailedAttempts(0)
            prefs.setPinLockoutUntilMs(0L)
            // Transparently upgrade legacy SHA-256 hash to PBKDF2
            if (version < 2) {
                setPin(pin)
            }
        } else {
            val attempts = prefs.getPinFailedAttempts() + 1
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                prefs.setPinFailedAttempts(0)
                prefs.setPinLockoutUntilMs(System.currentTimeMillis() + LOCKOUT_DURATION_MS)
            } else {
                prefs.setPinFailedAttempts(attempts)
            }
        }
        return ok
    }

    fun removePin() {
        prefs.clearPin()
    }

    private fun hashPinPbkdf2(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        return Base64.encodeToString(derived, Base64.NO_WRAP)
    }

    private fun hashPinLegacySha256(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin:qalamnotes".toByteArray(Charsets.UTF_8)
        return Base64.encodeToString(digest.digest(input), Base64.NO_WRAP)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }

    fun canUseBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    prefs.setPinFailedAttempts(0)
                    prefs.setPinLockoutUntilMs(0L)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .build()
        prompt.authenticate(info)
    }

    companion object {
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L
        const val PBKDF2_ITERATIONS = 12_000
    }
}
