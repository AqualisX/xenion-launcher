package com.xenoorigin.xenion.ui

import androidx.compose.runtime.snapshots.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** บั๊กที่ผู้ใช้เจอ: สวิตช์/แถบเลื่อนใน Settings กดแล้วไม่เปลี่ยน เพราะค่าที่อ่านไม่ใช่ state ของ Compose */
class ObservableSettingsTest {
    private class Backing : KeyValue {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String) { m[key] = value }
    }

    @Test fun readingASettingIsObservedByCompose() {
        val kv = ObservableKeyValue(Backing())
        val reads = mutableListOf<Any>()
        val snap = Snapshot.takeSnapshot(readObserver = { reads += it })
        try { snap.enter { Settings(kv).bool(Setting.ReduceMotion) } } finally { snap.dispose() }
        assertTrue("reading a setting must register a Compose state read", reads.isNotEmpty())
    }

    @Test fun writesGoThroughToStorageAndAreVisible() {
        val backing = Backing()
        val kv = ObservableKeyValue(backing)
        Settings(kv).set(Setting.ButtonSize, 150)
        assertEquals(150, Settings(kv).int(Setting.ButtonSize))
        assertEquals("150", backing.m[Setting.ButtonSize.key])
    }

    @Test fun existingStoredValuesAreReadThrough() {
        val backing = Backing().apply { m[Setting.BlurStrength.key] = "30" }
        assertEquals(30, Settings(ObservableKeyValue(backing)).int(Setting.BlurStrength))
    }
}
