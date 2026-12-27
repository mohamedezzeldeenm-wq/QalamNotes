package com.qalamnotes.app

import com.qalamnotes.app.core.storage.OpenTabsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenTabsManagerTest {

    @Test
    fun opensMultipleTabsAndSwitchesActive() {
        val mgr = OpenTabsManager(maxTabs = 5)
        mgr.openNote("n1")
        mgr.openNote("n2")
        mgr.openNote("n3")
        assertEquals(listOf("n1", "n2", "n3"), mgr.openTabIds.value)
        assertEquals("n3", mgr.activeTabId.value)

        // Re-opening existing note focuses it without duplicating
        mgr.openNote("n1")
        assertEquals(listOf("n1", "n2", "n3"), mgr.openTabIds.value)
        assertEquals("n1", mgr.activeTabId.value)
    }

    @Test
    fun closesActiveTabAndSelectsNeighbor() {
        val mgr = OpenTabsManager()
        mgr.openNote("a")
        mgr.openNote("b")
        mgr.openNote("c")
        val nextAfterClosingC = mgr.closeTab("c")
        assertEquals("b", nextAfterClosingC)
        assertEquals(listOf("a", "b"), mgr.openTabIds.value)

        val nextAfterClosingB = mgr.closeTab("b")
        assertEquals("a", nextAfterClosingB)

        val nextAfterClosingA = mgr.closeTab("a")
        assertNull(nextAfterClosingA)
    }
}
