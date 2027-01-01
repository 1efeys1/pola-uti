package com.polauti.app.data

import android.content.Context
import com.polauti.app.print.PrintContentMode
import com.polauti.app.print.PrintSheetItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class A4DraftStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _draftCount = MutableStateFlow(readRawCount())
    val draftCount: StateFlow<Int> = _draftCount.asStateFlow()

    private fun readRawCount(): Int {
        val raw = prefs.getString(KEY_ITEMS_JSON, null) ?: return 0
        return runCatching { JSONArray(raw).length() }.getOrDefault(0)
    }

    fun loadDraft(projectsById: Map<Long, ProjectEntity>): List<PrintSheetItem> {
        val raw = prefs.getString(KEY_ITEMS_JSON, null) ?: return emptyList()
        val parsed = runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<PrintSheetItem>(array.length())
            var uid = 1L
            var droppedAny = false
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val projectId = obj.optLong("projectId", -1L)
                val project = projectsById[projectId]
                if (project == null) {
                    droppedAny = true
                    continue
                }
                val modeName = obj.optString("contentMode", PrintContentMode.LINE.name)
                val mode = if (modeName == PrintContentMode.ORIGINAL.name) {
                    PrintContentMode.ORIGINAL
                } else {
                    PrintContentMode.LINE
                }
                result.add(
                    PrintSheetItem(
                        uid = uid++,
                        projectId = projectId,
                        title = project.title,
                        aspectRatio = project.aspectRatio,
                        xCm = obj.optDouble("xCm", 1.0).toFloat(),
                        yCm = obj.optDouble("yCm", 1.0).toFloat(),
                        widthCm = obj.optDouble("widthCm", project.widthCm.toDouble()).toFloat(),
                        rotationDeg = obj.optInt("rotationDeg", 0),
                        isMirrored = obj.optBoolean("isMirrored", project.isMirrored),
                        contentMode = mode,
                    ),
                )
            }
            if (droppedAny) {
                saveDraft(result)
            } else {
                _draftCount.value = result.size
            }
            result
        }
        return parsed.getOrElse {
            clearDraft()
            emptyList()
        }
    }

    fun saveDraft(items: List<PrintSheetItem>) {
        if (items.isEmpty()) {
            clearDraft()
            return
        }
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("projectId", item.projectId)
                put("xCm", item.xCm.toDouble())
                put("yCm", item.yCm.toDouble())
                put("widthCm", item.widthCm.toDouble())
                put("rotationDeg", item.rotationDeg)
                put("isMirrored", item.isMirrored)
                put("contentMode", item.contentMode.name)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_ITEMS_JSON, array.toString()).apply()
        _draftCount.value = items.size
    }

    fun clearDraft() {
        prefs.edit().remove(KEY_ITEMS_JSON).apply()
        _draftCount.value = 0
    }

    companion object {
        private const val PREFS_NAME = "pola_uti_a4_draft"
        private const val KEY_ITEMS_JSON = "items_json"
    }
}
