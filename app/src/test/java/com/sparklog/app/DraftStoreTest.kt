package com.sparklog.app

import com.sparklog.app.data.local.ActionLogDraft
import com.sparklog.app.data.local.AiProfileDraft
import com.sparklog.app.data.local.DraftStore
import com.sparklog.app.data.local.KeyValueStorage
import com.sparklog.app.data.local.MilestoneDraft
import com.sparklog.app.data.local.ReflectionDraft
import com.sparklog.app.data.local.SparkItemDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DraftStoreTest {

    private class InMemoryStorage : KeyValueStorage {
        private val map = mutableMapOf<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
    }

    @Test
    fun savesRestoresAndClearsAllEditDraftTypesIndependently() {
        val store = DraftStore(InMemoryStorage())

        // 1. Create vs Edit item drafts are isolated
        val createDraft = SparkItemDraft(title = "学陶艺", motivation = "周末放松", excitement = 5)
        val editDraft = SparkItemDraft(title = "手冲咖啡进阶", motivation = "练控水", excitement = 4)
        store.saveItemDraft(null, createDraft)
        store.saveItemDraft("item-1", editDraft)

        assertEquals("学陶艺", store.loadItemDraft(null)?.title)
        assertEquals("手冲咖啡进阶", store.loadItemDraft("item-1")?.title)

        store.clearItemDraft(null)
        assertNull(store.loadItemDraft(null))
        assertNotNull(store.loadItemDraft("item-1"))

        // 2. Action log draft
        store.saveActionLogDraft("item-1", ActionLogDraft(content = "练了 20 分钟绕圈注水", blocker = "水流偏快", minutesText = "20"))
        assertEquals("水流偏快", store.loadActionLogDraft("item-1")?.blocker)
        store.clearActionLogDraft("item-1")
        assertNull(store.loadActionLogDraft("item-1"))

        // 3. Milestone draft
        store.saveMilestoneDraft("item-1", MilestoneDraft(title = "盲测三支豆子", note = "区分水洗与日晒"))
        assertEquals("盲测三支豆子", store.loadMilestoneDraft("item-1")?.title)
        store.clearMilestoneDraft("item-1")
        assertNull(store.loadMilestoneDraft("item-1"))

        // 4. Reflection draft
        store.saveReflectionDraft("item-1", "MASTERED", ReflectionDraft(note = "已经能稳定冲出甜感"))
        assertEquals("已经能稳定冲出甜感", store.loadReflectionDraft("item-1", "MASTERED")?.note)
        store.clearReflectionDraft("item-1", "MASTERED")
        assertNull(store.loadReflectionDraft("item-1", "MASTERED"))

        // 5. AI profile draft
        store.saveAiProfileDraft(null, AiProfileDraft(name = "DeepSeek Flash", model = "deepseek-flash", apiKey = "sk-temp"))
        assertEquals("deepseek-flash", store.loadAiProfileDraft(null)?.model)
        store.clearAiProfileDraft(null)
        assertNull(store.loadAiProfileDraft(null))
    }
}
