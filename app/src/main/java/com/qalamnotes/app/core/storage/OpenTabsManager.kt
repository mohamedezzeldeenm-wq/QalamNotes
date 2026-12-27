package com.qalamnotes.app.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages browser-style open note tabs across the top of QalamNotes (Samsung Notes style).
 * Works identically on phones, foldables, and large tablets.
 */
class OpenTabsManager(private val maxTabs: Int = 12) {

    private val _openTabIds = MutableStateFlow<List<String>>(emptyList())
    val openTabIds: StateFlow<List<String>> = _openTabIds.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    fun openNote(noteId: String) {
        if (noteId.isBlank()) return
        val current = _openTabIds.value
        if (noteId !in current) {
            val next = if (current.size >= maxTabs) {
                current.drop(1) + noteId
            } else {
                current + noteId
            }
            _openTabIds.value = next
        }
        _activeTabId.value = noteId
    }

    /**
     * Closes the given tab and returns the next active note ID (or null if no tabs remain).
     */
    fun closeTab(noteId: String): String? {
        val current = _openTabIds.value
        val idx = current.indexOf(noteId)
        if (idx == -1) return _activeTabId.value

        val updated = current.filterNot { it == noteId }
        _openTabIds.value = updated

        val nextActive = if (_activeTabId.value == noteId) {
            when {
                updated.isEmpty() -> null
                idx >= updated.size -> updated.last()
                else -> updated[idx]
            }
        } else {
            _activeTabId.value
        }
        _activeTabId.value = nextActive
        return nextActive
    }

    fun pruneMissing(validIds: Set<String>) {
        val updated = _openTabIds.value.filter { it in validIds }
        if (updated.size != _openTabIds.value.size) {
            _openTabIds.value = updated
            if (_activeTabId.value !in updated) {
                _activeTabId.value = updated.lastOrNull()
            }
        }
    }
}
