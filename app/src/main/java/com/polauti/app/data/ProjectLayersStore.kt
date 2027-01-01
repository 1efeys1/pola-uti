package com.polauti.app.data

import com.polauti.app.ui.project.DrawingLayer
import com.polauti.app.ui.project.ManualStroke
import com.polauti.app.ui.project.Point2D
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StoredProjectLayers(
    val layers: List<DrawingLayer>,
    val activeLayerId: String,
    val nextLayerNumber: Int,
    val lineWidthScale: Float = 1.0f,
)

class ProjectLayersStore(
    private val fileStore: ProjectFileStore,
) {
    private fun layersFile(projectId: Long): File =
        File(fileStore.projectDir(projectId), LAYERS_FILE_NAME)

    fun load(projectId: Long): StoredProjectLayers? {
        val file = layersFile(projectId)
        if (!file.exists()) return null
        return runCatching { deserializeJson(file.readText()) }.getOrNull()
    }

    fun save(projectId: Long, data: StoredProjectLayers) {
        val file = layersFile(projectId)
        file.parentFile?.mkdirs()
        file.writeText(serializeJson(data))
    }

    fun delete(projectId: Long) {
        val file = layersFile(projectId)
        if (file.exists()) file.delete()
    }

    fun loadLineWidthScale(projectId: Long): Float {
        val file = layersFile(projectId)
        if (!file.exists()) return 1.0f
        return runCatching {
            val obj = JSONObject(file.readText())
            obj.optDouble("lineWidthScale", 1.0).toFloat().coerceAtLeast(0.05f)
        }.getOrDefault(1.0f)
    }

    companion object {
        private const val LAYERS_FILE_NAME = "layers.json"

        internal fun serializeJson(snapshot: StoredProjectLayers): String {
            val root = JSONObject()
            root.put("activeLayerId", snapshot.activeLayerId)
            root.put("nextLayerNumber", snapshot.nextLayerNumber)
            root.put("lineWidthScale", snapshot.lineWidthScale.toDouble())

            val layersArr = JSONArray()
            for (layer in snapshot.layers) {
                val layerObj = JSONObject()
                layerObj.put("id", layer.id)
                layerObj.put("name", layer.name)
                layerObj.put("isBase", layer.isBase)
                layerObj.put("isVisible", layer.isVisible)

                val strokesArr = JSONArray()
                for (stroke in layer.strokes) {
                    val strokeObj = JSONObject()
                    strokeObj.put("isDrawInk", stroke.isDrawInk)
                    strokeObj.put("radiusBasePx", stroke.radiusBasePx.toDouble())

                    val ptsArr = JSONArray()
                    for (pt in stroke.points) {
                        ptsArr.put(pt.x.toDouble())
                        ptsArr.put(pt.y.toDouble())
                    }
                    strokeObj.put("points", ptsArr)
                    strokesArr.put(strokeObj)
                }
                layerObj.put("strokes", strokesArr)
                layersArr.put(layerObj)
            }
            root.put("layers", layersArr)
            return root.toString()
        }

        internal fun deserializeJson(raw: String): StoredProjectLayers? {
            if (raw.isBlank()) return null
            val root = JSONObject(raw)
            val layersArr = root.optJSONArray("layers") ?: return null
            val parsedLayers = ArrayList<DrawingLayer>(layersArr.length())

            for (i in 0 until layersArr.length()) {
                val lObj = layersArr.optJSONObject(i) ?: continue
                val id = lObj.optString("id").trim()
                if (id.isEmpty()) continue
                val name = lObj.optString("name", "Layer").trim().ifEmpty { "Layer" }
                val isBase = lObj.optBoolean("isBase", id == DrawingLayer.BASE_LAYER_ID)
                val isVisible = lObj.optBoolean("isVisible", true)

                val strokesArr = lObj.optJSONArray("strokes")
                val strokes = ArrayList<ManualStroke>(strokesArr?.length() ?: 0)
                if (strokesArr != null) {
                    for (sIdx in 0 until strokesArr.length()) {
                        val sObj = strokesArr.optJSONObject(sIdx) ?: continue
                        val isDrawInk = sObj.optBoolean("isDrawInk", true)
                        val radiusBasePx = sObj.optDouble("radiusBasePx", 2.0).toFloat()
                        val ptsArr = sObj.optJSONArray("points") ?: continue
                        val pairCount = ptsArr.length() / 2
                        val pts = ArrayList<Point2D>(pairCount)
                        for (pIdx in 0 until pairCount) {
                            val x = ptsArr.optDouble(pIdx * 2, 0.0).toFloat()
                            val y = ptsArr.optDouble(pIdx * 2 + 1, 0.0).toFloat()
                            if (x.isFinite() && y.isFinite()) {
                                pts.add(Point2D(x, y))
                            }
                        }
                        if (pts.isNotEmpty()) {
                            strokes.add(
                                ManualStroke(
                                    isDrawInk = isDrawInk,
                                    radiusBasePx = radiusBasePx.coerceAtLeast(0.5f),
                                    points = pts,
                                ),
                            )
                        }
                    }
                }
                parsedLayers.add(
                    DrawingLayer(
                        id = id,
                        name = name,
                        isBase = isBase,
                        isVisible = isVisible,
                        strokes = strokes,
                    ),
                )
            }

            if (parsedLayers.isEmpty()) return null
            // Keep Layer Dasar pinned at index 0.
            val baseLayer = parsedLayers.firstOrNull { it.isBase }
                ?: DrawingLayer(id = DrawingLayer.BASE_LAYER_ID, name = "Layer Dasar", isBase = true)
            val orderedLayers = buildList {
                add(baseLayer)
                parsedLayers.filterNot { it.isBase }.forEach(::add)
            }

            val rawActiveId = root.optString("activeLayerId", "")
            val activeLayerId = if (orderedLayers.any { it.id == rawActiveId }) {
                rawActiveId
            } else {
                orderedLayers.last().id
            }
            val nextLayerNumber = root.optInt("nextLayerNumber", orderedLayers.size).coerceAtLeast(2)
            val lineWidthScale = root.optDouble("lineWidthScale", 1.0).toFloat().coerceAtLeast(0.05f)

            return StoredProjectLayers(
                layers = orderedLayers,
                activeLayerId = activeLayerId,
                nextLayerNumber = nextLayerNumber,
                lineWidthScale = lineWidthScale,
            )
        }
    }
}
