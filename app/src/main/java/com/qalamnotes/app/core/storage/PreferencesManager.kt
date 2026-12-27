package com.qalamnotes.app.core.storage

import android.content.Context
import android.content.SharedPreferences
import com.qalamnotes.app.core.i18n.AppLanguage
import com.qalamnotes.app.core.theme.ThemeMode
import com.qalamnotes.app.data.model.ConflictStrategy
import com.qalamnotes.app.data.model.DriveStorageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("qalam_notes_prefs", Context.MODE_PRIVATE)

    val deviceId: String = prefs.getString(KEY_DEVICE_ID, null) ?: run {
        val id = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        id
    }

    private val _language = MutableStateFlow(
        AppLanguage.entries.firstOrNull { it.code == prefs.getString(KEY_LANG, "ar") }
            ?: AppLanguage.ARABIC
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _isGridView = MutableStateFlow(prefs.getBoolean(KEY_GRID_VIEW, true))
    val isGridView: StateFlow<Boolean> = _isGridView.asStateFlow()

    private val _stylusOnly = MutableStateFlow(prefs.getBoolean(KEY_STYLUS_ONLY, false))
    val stylusOnly: StateFlow<Boolean> = _stylusOnly.asStateFlow()

    private val _autoSync = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SYNC, true))
    val autoSync: StateFlow<Boolean> = _autoSync.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, false))
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _driveStorageMode = MutableStateFlow(
        runCatching {
            DriveStorageMode.valueOf(
                prefs.getString(KEY_DRIVE_MODE, DriveStorageMode.VISIBLE_FOLDER.name)!!
            )
        }.getOrDefault(DriveStorageMode.VISIBLE_FOLDER)
    )
    val driveStorageMode: StateFlow<DriveStorageMode> = _driveStorageMode.asStateFlow()

    private val _conflictStrategy = MutableStateFlow(
        runCatching {
            ConflictStrategy.valueOf(
                prefs.getString(KEY_CONFLICT, ConflictStrategy.NEWEST_WINS.name)!!
            )
        }.getOrDefault(ConflictStrategy.NEWEST_WINS)
    )
    val conflictStrategy: StateFlow<ConflictStrategy> = _conflictStrategy.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(prefs.getLong(KEY_LAST_SYNC, 0L))
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _connectedEmail = MutableStateFlow(prefs.getString(KEY_DRIVE_EMAIL, null))
    val connectedEmail: StateFlow<String?> = _connectedEmail.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC, true))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _autoEmptyTrash = MutableStateFlow(prefs.getBoolean(KEY_AUTO_EMPTY_TRASH, true))
    val autoEmptyTrash: StateFlow<Boolean> = _autoEmptyTrash.asStateFlow()

    private val _hasPin = MutableStateFlow(!prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty())
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _driveFolderId = MutableStateFlow(prefs.getString(KEY_DRIVE_FOLDER_ID, null))
    val driveFolderId: StateFlow<String?> = _driveFolderId.asStateFlow()

    private val _batterySaverSync = MutableStateFlow(prefs.getBoolean(KEY_BATTERY_SAVER_SYNC, true))
    val batterySaverSync: StateFlow<Boolean> = _batterySaverSync.asStateFlow()

    private val _chargingOnlySync = MutableStateFlow(prefs.getBoolean(KEY_CHARGING_ONLY_SYNC, false))
    val chargingOnlySync: StateFlow<Boolean> = _chargingOnlySync.asStateFlow()

    private val _autoLockOnBackground = MutableStateFlow(prefs.getBoolean(KEY_AUTO_LOCK_BG, true))
    val autoLockOnBackground: StateFlow<Boolean> = _autoLockOnBackground.asStateFlow()

    private val _screenSecurityEnabled = MutableStateFlow(prefs.getBoolean(KEY_SCREEN_SECURITY, true))
    val screenSecurityEnabled: StateFlow<Boolean> = _screenSecurityEnabled.asStateFlow()

    private val _geminiApiKey = MutableStateFlow(prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty())
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _geminiModel = MutableStateFlow(
        prefs.getString(KEY_GEMINI_MODEL, DEFAULT_GEMINI_MODEL) ?: DEFAULT_GEMINI_MODEL
    )
    val geminiModel: StateFlow<String> = _geminiModel.asStateFlow()

    private val _meetingLanguageHint = MutableStateFlow(
        prefs.getString(KEY_MEETING_LANG, "AUTO") ?: "AUTO"
    )
    val meetingLanguageHint: StateFlow<String> = _meetingLanguageHint.asStateFlow()

    var hasSeeded: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(value) = prefs.edit().putBoolean(KEY_SEEDED, value).apply()

    fun setLanguage(lang: AppLanguage) {
        prefs.edit().putString(KEY_LANG, lang.code).apply()
        _language.value = lang
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setGridView(grid: Boolean) {
        prefs.edit().putBoolean(KEY_GRID_VIEW, grid).apply()
        _isGridView.value = grid
    }

    fun setStylusOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STYLUS_ONLY, enabled).apply()
        _stylusOnly.value = enabled
    }

    fun setAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _autoSync.value = enabled
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _wifiOnly.value = enabled
    }

    fun setBatterySaverSync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATTERY_SAVER_SYNC, enabled).apply()
        _batterySaverSync.value = enabled
    }

    fun setChargingOnlySync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHARGING_ONLY_SYNC, enabled).apply()
        _chargingOnlySync.value = enabled
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_LOCK_BG, enabled).apply()
        _autoLockOnBackground.value = enabled
    }

    fun setScreenSecurityEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREEN_SECURITY, enabled).apply()
        _screenSecurityEnabled.value = enabled
    }

    fun setGeminiApiKey(key: String) {
        val trimmed = key.trim()
        prefs.edit().putString(KEY_GEMINI_API_KEY, trimmed).apply()
        _geminiApiKey.value = trimmed
    }

    fun setGeminiModel(model: String) {
        prefs.edit().putString(KEY_GEMINI_MODEL, model).apply()
        _geminiModel.value = model
    }

    fun setMeetingLanguageHint(hint: String) {
        prefs.edit().putString(KEY_MEETING_LANG, hint).apply()
        _meetingLanguageHint.value = hint
    }

    fun setDriveStorageMode(mode: DriveStorageMode) {
        prefs.edit().putString(KEY_DRIVE_MODE, mode.name).apply()
        _driveStorageMode.value = mode
    }

    fun setConflictStrategy(strategy: ConflictStrategy) {
        prefs.edit().putString(KEY_CONFLICT, strategy.name).apply()
        _conflictStrategy.value = strategy
    }

    fun setLastSyncTimestamp(ts: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, ts).apply()
        _lastSyncTimestamp.value = ts
    }

    fun setConnectedEmail(email: String?) {
        prefs.edit().putString(KEY_DRIVE_EMAIL, email).apply()
        _connectedEmail.value = email
    }

    fun setDriveFolderId(id: String?) {
        prefs.edit().putString(KEY_DRIVE_FOLDER_ID, id).apply()
        _driveFolderId.value = id
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
        _biometricEnabled.value = enabled
    }

    fun setAutoEmptyTrash(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_EMPTY_TRASH, enabled).apply()
        _autoEmptyTrash.value = enabled
    }

    fun getPinHash(): String? = prefs.getString(KEY_PIN_HASH, null)
    fun getPinSalt(): String? = prefs.getString(KEY_PIN_SALT, null)
    fun getPinVersion(): Int = prefs.getInt(KEY_PIN_VERSION, 1)

    fun savePin(salt: String, hash: String, version: Int = 2) {
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putInt(KEY_PIN_VERSION, version)
            .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
            .apply()
        _hasPin.value = true
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_VERSION)
            .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
            .apply()
        _hasPin.value = false
    }

    fun getPinFailedAttempts(): Int = prefs.getInt(KEY_PIN_FAILED_ATTEMPTS, 0)
    fun setPinFailedAttempts(count: Int) = prefs.edit().putInt(KEY_PIN_FAILED_ATTEMPTS, count).apply()
    fun getPinLockoutUntilMs(): Long = prefs.getLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
    fun setPinLockoutUntilMs(ts: Long) = prefs.edit().putLong(KEY_PIN_LOCKOUT_UNTIL, ts).apply()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_LANG = "language"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_GRID_VIEW = "grid_view"
        private const val KEY_STYLUS_ONLY = "stylus_only"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_BATTERY_SAVER_SYNC = "battery_saver_sync"
        private const val KEY_CHARGING_ONLY_SYNC = "charging_only_sync"
        private const val KEY_AUTO_LOCK_BG = "auto_lock_bg"
        private const val KEY_SCREEN_SECURITY = "screen_security"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_MEETING_LANG = "meeting_lang_hint"
        private const val KEY_DRIVE_MODE = "drive_storage_mode"
        private const val KEY_CONFLICT = "conflict_strategy"
        private const val KEY_LAST_SYNC = "last_sync_ts"
        private const val KEY_DRIVE_EMAIL = "drive_email"
        private const val KEY_DRIVE_FOLDER_ID = "drive_folder_id"
        private const val KEY_BIOMETRIC = "biometric_enabled"
        private const val KEY_AUTO_EMPTY_TRASH = "auto_empty_trash"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_VERSION = "pin_version"
        private const val KEY_PIN_FAILED_ATTEMPTS = "pin_failed_attempts"
        private const val KEY_PIN_LOCKOUT_UNTIL = "pin_lockout_until"
        private const val KEY_SEEDED = "has_seeded_v1"
    }
}
