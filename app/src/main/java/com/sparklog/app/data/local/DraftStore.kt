package com.sparklog.app.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface KeyValueStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

class SharedPrefsKeyValueStorage(
    private val prefs: SharedPreferences
) : KeyValueStorage {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

@Serializable
data class SparkItemDraft(
    val title: String = "",
    val category: String = "",
    val tags: String = "",
    val statusName: String = "",
    val motivation: String = "",
    val excitement: Int = 4,
    val barrierName: String = "",
    val referenceNotes: String = "",
    val excludeFromGlobalAi: Boolean = false,
    val showAdvanced: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun hasMeaningfulContent(): Boolean =
        title.isNotBlank() || motivation.isNotBlank() || tags.isNotBlank() || referenceNotes.isNotBlank()
}

@Serializable
data class ActionLogDraft(
    val content: String = "",
    val blocker: String = "",
    val minutesText: String = "30",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun hasMeaningfulContent(): Boolean = content.isNotBlank() || blocker.isNotBlank()
}

@Serializable
data class MilestoneDraft(
    val title: String = "",
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun hasMeaningfulContent(): Boolean = title.isNotBlank() || note.isNotBlank()
}

@Serializable
data class ReflectionDraft(
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun hasMeaningfulContent(): Boolean = note.isNotBlank()
}

@Serializable
data class AiProfileDraft(
    val name: String = "",
    val providerTypeName: String = "",
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val enableThinking: Boolean = false,
    val reasoningEffort: String = "medium",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun hasMeaningfulContent(): Boolean =
        name.isNotBlank() || baseUrl.isNotBlank() || apiKey.isNotBlank() || model.isNotBlank()
}

/**
 * Persists in-progress drafts for every editable surface so accidental Back presses,
 * gesture dismissals, or process restarts never lose user-written content.
 */
class DraftStore(
    private val storage: KeyValueStorage
) {
    constructor(context: Context) : this(
        SharedPrefsKeyValueStorage(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        )
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // --- Item Create / Edit ---

    private fun itemKey(editingItemId: String?): String =
        if (editingItemId.isNullOrBlank()) "draft_item_create" else "draft_item_edit_$editingItemId"

    fun loadItemDraft(editingItemId: String?): SparkItemDraft? {
        val raw = storage.getString(itemKey(editingItemId)) ?: return null
        return runCatching { json.decodeFromString<SparkItemDraft>(raw) }.getOrNull()
    }

    fun saveItemDraft(editingItemId: String?, draft: SparkItemDraft) {
        storage.putString(itemKey(editingItemId), json.encodeToString(draft))
    }

    fun clearItemDraft(editingItemId: String?) {
        storage.remove(itemKey(editingItemId))
    }

    // --- Action Log ---

    private fun actionLogKey(itemId: String): String = "draft_action_log_$itemId"

    fun loadActionLogDraft(itemId: String): ActionLogDraft? {
        val raw = storage.getString(actionLogKey(itemId)) ?: return null
        return runCatching { json.decodeFromString<ActionLogDraft>(raw) }.getOrNull()
    }

    fun saveActionLogDraft(itemId: String, draft: ActionLogDraft) {
        storage.putString(actionLogKey(itemId), json.encodeToString(draft))
    }

    fun clearActionLogDraft(itemId: String) {
        storage.remove(actionLogKey(itemId))
    }

    // --- Milestone ---

    private fun milestoneKey(itemId: String): String = "draft_milestone_$itemId"

    fun loadMilestoneDraft(itemId: String): MilestoneDraft? {
        val raw = storage.getString(milestoneKey(itemId)) ?: return null
        return runCatching { json.decodeFromString<MilestoneDraft>(raw) }.getOrNull()
    }

    fun saveMilestoneDraft(itemId: String, draft: MilestoneDraft) {
        storage.putString(milestoneKey(itemId), json.encodeToString(draft))
    }

    fun clearMilestoneDraft(itemId: String) {
        storage.remove(milestoneKey(itemId))
    }

    // --- Status Reflection ---

    private fun reflectionKey(itemId: String, statusName: String): String =
        "draft_reflection_${itemId}_$statusName"

    fun loadReflectionDraft(itemId: String, statusName: String): ReflectionDraft? {
        val raw = storage.getString(reflectionKey(itemId, statusName)) ?: return null
        return runCatching { json.decodeFromString<ReflectionDraft>(raw) }.getOrNull()
    }

    fun saveReflectionDraft(itemId: String, statusName: String, draft: ReflectionDraft) {
        storage.putString(reflectionKey(itemId, statusName), json.encodeToString(draft))
    }

    fun clearReflectionDraft(itemId: String, statusName: String) {
        storage.remove(reflectionKey(itemId, statusName))
    }

    // --- AI Provider Profile ---

    private fun aiProfileKey(profileId: String?): String =
        if (profileId.isNullOrBlank()) "draft_ai_profile_create" else "draft_ai_profile_edit_$profileId"

    fun loadAiProfileDraft(profileId: String?): AiProfileDraft? {
        val raw = storage.getString(aiProfileKey(profileId)) ?: return null
        return runCatching { json.decodeFromString<AiProfileDraft>(raw) }.getOrNull()
    }

    fun saveAiProfileDraft(profileId: String?, draft: AiProfileDraft) {
        storage.putString(aiProfileKey(profileId), json.encodeToString(draft))
    }

    fun clearAiProfileDraft(profileId: String?) {
        storage.remove(aiProfileKey(profileId))
    }

    companion object {
        const val PREFS_NAME = "sparklog_edit_drafts"
    }
}
