package com.example.data.local

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LocalBackupImportResult(
    val projectsImported: Int,
    val palettesImported: Int
)

object LocalBackupManager {

    fun exportSingleProjectJson(project: LocalProjectEntity): String {
        return JSONObject().apply {
            put("schema", "zchilucxs_project_v1")
            put("exportedAtMillis", System.currentTimeMillis())
            put("project", projectToJson(project))
        }.toString(2)
    }

    fun importSingleProjectJson(rawJson: String, ownerUsername: String): LocalProjectEntity? {
        return try {
            val root = JSONObject(rawJson)
            val obj = if (root.has("project")) root.getJSONObject("project") else root
            jsonToProject(obj, ownerUsername, regenerateId = true)
        } catch (_: Exception) {
            null
        }
    }

    fun exportFullBackupJson(
        projects: List<LocalProjectEntity>,
        palettes: List<SavedPaletteEntity>,
        settings: StudioSettings
    ): String {
        val projArr = JSONArray()
        projects.forEach { projArr.put(projectToJson(it)) }

        val palArr = JSONArray()
        palettes.forEach { pal ->
            palArr.put(
                JSONObject().apply {
                    put("id", pal.id)
                    put("name", pal.name)
                    put("colorsCsv", pal.colorsCsv)
                    put("harmonyName", pal.harmonyName)
                    put("createdAtMillis", pal.createdAtMillis)
                }
            )
        }

        return JSONObject().apply {
            put("schema", "zchilucxs_full_backup_v1")
            put("exportedAtMillis", System.currentTimeMillis())
            put("projects", projArr)
            put("palettes", palArr)
            put("settings", JSONObject(settings.toExportJson()))
        }.toString(2)
    }

    fun parseFullBackupJson(
        rawJson: String,
        ownerUsername: String
    ): Pair<List<LocalProjectEntity>, List<SavedPaletteEntity>>? {
        return try {
            val root = JSONObject(rawJson)
            val projArr = root.optJSONArray("projects") ?: JSONArray()
            val projects = mutableListOf<LocalProjectEntity>()
            for (i in 0 until projArr.length()) {
                val obj = projArr.optJSONObject(i) ?: continue
                jsonToProject(obj, ownerUsername, regenerateId = false)?.let { projects.add(it) }
            }
            val palArr = root.optJSONArray("palettes") ?: JSONArray()
            val palettes = mutableListOf<SavedPaletteEntity>()
            for (i in 0 until palArr.length()) {
                val obj = palArr.optJSONObject(i) ?: continue
                palettes.add(
                    SavedPaletteEntity(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = obj.optString("name", "Imported Palette"),
                        colorsCsv = obj.optString("colorsCsv", "#2563EB"),
                        harmonyName = obj.optString("harmonyName", "Custom"),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }
            projects to palettes
        } catch (_: Exception) {
            null
        }
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open output stream"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val txt = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read file"))
                Result.success(txt)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveReportFile(context: Context, title: String, content: String): Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "reports").apply { mkdirs() }
                val safe = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "studio_report" }
                val file = File(dir, "${safe}_${System.currentTimeMillis()}.md")
                file.writeText(content, Charsets.UTF_8)
                Result.success(file)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun projectToJson(p: LocalProjectEntity): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("title", p.title)
        put("editorType", p.editorType)
        put("canvasWidth", p.canvasWidth)
        put("canvasHeight", p.canvasHeight)
        put("accentHex", p.accentHex)
        put("layerCount", p.layerCount)
        put("summaryText", p.summaryText)
        put("payloadJson", p.payloadJson)
        put("imageUriString", p.imageUriString ?: JSONObject.NULL)
        put("updatedAtMillis", p.updatedAtMillis)
        put("folder", p.folder)
        put("isFavorite", p.isFavorite)
        put("isDeleted", p.isDeleted)
        put("deletedAtMillis", p.deletedAtMillis)
        put("ownerUsername", p.ownerUsername)
    }

    private fun jsonToProject(
        obj: JSONObject,
        fallbackOwner: String,
        regenerateId: Boolean
    ): LocalProjectEntity? {
        val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
        val payload = obj.optString("payloadJson", "")
        val id = if (regenerateId) UUID.randomUUID().toString() else obj.optString("id").ifBlank { UUID.randomUUID().toString() }
        return LocalProjectEntity(
            id = id,
            title = title,
            editorType = obj.optString("editorType", "BANNER"),
            canvasWidth = obj.optInt("canvasWidth", 1080).coerceIn(64, 8192),
            canvasHeight = obj.optInt("canvasHeight", 1080).coerceIn(64, 8192),
            accentHex = obj.optString("accentHex", "#2563EB"),
            layerCount = obj.optInt("layerCount", 1).coerceAtLeast(0),
            summaryText = obj.optString("summaryText", "Imported Project"),
            payloadJson = payload,
            imageUriString = obj.optString("imageUriString").takeIf { it.isNotBlank() && it != "null" },
            updatedAtMillis = System.currentTimeMillis(),
            folder = obj.optString("folder", "General").ifBlank { "General" },
            isFavorite = obj.optBoolean("isFavorite", false),
            isDeleted = false,
            deletedAtMillis = 0L,
            thumbnailPath = null,
            ownerUsername = obj.optString("ownerUsername", fallbackOwner).ifBlank { fallbackOwner }
        )
    }
}
