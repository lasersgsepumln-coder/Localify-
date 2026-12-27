package com.example.ai

import android.util.Log
import com.example.data.FormatUtils
import com.example.data.MediaCategory
import com.example.data.MediaItemEntity
import com.example.data.PlaylistModel
import com.example.ui.theme.UiMod
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "LocalifyAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_TRACKS_IN_CONTEXT = 220
private const val MAX_PLAYLISTS_IN_CONTEXT = 50
private const val MAX_HISTORY_TURNS = 10

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiActionType {
    CREATE_PLAYLIST,
    ADD_TO_PLAYLIST,
    REMOVE_FROM_PLAYLIST,
    PLAY_TRACK,
    ADD_TO_QUEUE,
    SET_CATEGORY,
    TOGGLE_FAVORITE,
    SET_UI_MOD,
    SET_LIGHT_MODE,
    OPEN_PLAYLIST,
    NONE;

    companion object {
        fun fromName(raw: String?): AiActionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class AiPlannedAction(
    val type: AiActionType,
    val playlistId: Long? = null,
    val playlistName: String? = null,
    val description: String? = null,
    val trackIds: List<Long> = emptyList(),
    val trackId: Long? = null,
    val audioOnly: Boolean? = null,
    val category: MediaCategory? = null,
    val uiMod: UiMod? = null,
    val lightMode: Boolean? = null
)

data class AiStructuredResponse(
    val reply: String,
    val actions: List<AiPlannedAction>
)

data class AiActionBadge(
    val label: String,
    val playlistId: Long? = null,
    val isSuccess: Boolean = true
)

data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val actions: List<AiActionBadge> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Loading(val label: String = "Pensando…") : AiUiState
    data class Error(val message: String, val failedPrompt: String) : AiUiState
}

data class LocalifyLibrarySnapshot(
    val tracks: List<MediaItemEntity>,
    val playlists: List<PlaylistModel>,
    val currentTrackId: Long?,
    val isPlaying: Boolean,
    val linkedFolderCount: Int,
    val activeMod: UiMod,
    val isLightMode: Boolean,
    val mixWithOtherApps: Boolean,
    val loopCurrentTrack: Boolean
)

class LocalifyAiRepository {

    private val systemPrompt = content {
        text(
            """
            Eres Localify AI, el asistente integrado dentro de la aplicación Android Localify.
            Responde SIEMPRE en español natural, claro, útil y conciso.

            Qué es y qué funciones tiene Localify (usa esta información exacta para soporte):
            - Es un reproductor local 100% offline-first de música, videos y pódcasts.
            - Carpetas vinculadas: escaneo mediante selector de carpetas del sistema (SAF) como "Localify Data", descargas de Seal (MP4, WEBM, MKV, MOV) y audio (MP3, M4A, FLAC, OGG, OPUS, WAV). Incluye botón "Reindexar" y auto-sync al iniciar.
            - Regla de 10 minutos: los videos, pódcasts y audios de 10 minutos o más guardan y reanudan su progreso automáticamente. Si un archivo se clasificó mal, desde el menú (⋮) de cada pista se puede mover y fijar como Música, Video o Pódcast.
            - Bucle infinito: en el reproductor expandido hay un botón de bucle de pista actual que repite esa canción hasta que el usuario cambie manualmente, sin borrar la cola.
            - Audio en segundo plano indestructible: dentro del reproductor expandido -> Audio Pro -> "Seguir sonando con juegos y otras apps" permite seguir escuchando música aunque se abran juegos como Roblox u otras apps con audio, hasta que el usuario pause manualmente.
            - Letras y notas: soporta importar archivos .lrc sincronizados y guardar notas locales por pista.
            - Audio Pro: ecualizador con presets, velocidad, crossfade, normalización y temporizador de apagado.
            - Personalización Absoluta: botón de paleta en Biblioteca/Inicio. Permite asignar portadas desde galería a playlists y canciones/videos (o extraer un frame del video sin modificar el archivo original), elegir 4 Mods (Neón, Noche, Material You, Glass), activar Modo Claro, ruleta libre de colores, fondo de pantalla global con opacidad/desenfoque, color base, exportar/importar perfil de tema JSON y restablecer defecto.
            - Exportación y respaldo: "Listas USB" exporta .m3u8, .txt y resumen para copiar/compartir; también importa .m3u y hace respaldo/restauración completa en JSON.

            Cómo interactuar con la biblioteca del usuario:
            - En cada mensaje del usuario recibirás el estado actual real de su biblioteca con IDs numéricos exactos.
            - Para crear una playlist y adjuntar canciones en un solo paso, emite CREATE_PLAYLIST con playlistName, description y trackIds (solo IDs reales que existan en el estado recibido).
            - Para añadir canciones a una playlist existente, emite ADD_TO_PLAYLIST con playlistId (exacto) y/o playlistName y trackIds.
            - Para quitar canciones de una playlist existente, emite REMOVE_FROM_PLAYLIST con playlistId y trackIds.
            - Para reproducir una pista o video, emite PLAY_TRACK con trackId (y audioOnly si pide modo solo audio).
            - Para añadir pistas a la cola de reproducción, emite ADD_TO_QUEUE con trackIds.
            - Para reclasificar una pista (Música/Video/Pódcast), emite SET_CATEGORY con trackId y category ("MUSIC", "VIDEO" o "PODCAST").
            - Para marcar/desmarcar favorito, emite TOGGLE_FAVORITE con trackId.
            - Para cambiar el mod visual, emite SET_UI_MOD con uiMod ("neon", "night", "material_you" o "glass").
            - Para activar/desactivar Modo Claro, emite SET_LIGHT_MODE con lightMode (true/false).
            - Para abrir una playlist existente, emite OPEN_PLAYLIST con playlistId.
            - Si el usuario solo hace una pregunta de soporte o conversación, deja actions vacío ([]).
            - NUNCA inventes IDs de canciones ni playlists que no estén en el resumen enviado.
            - Si la biblioteca está vacía y pide crear una playlist con canciones, crea la playlist vacía si dio un nombre y explícale brevemente que puede vincular su carpeta o cargar las demos locales desde Inicio para añadir pistas.
            - En tu campo "reply", confirma con naturalidad qué hiciste o explica la respuesta paso a paso sin mostrar JSON ni códigos internos.
            """.trimIndent()
        )
    }

    private val actionSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = listOf(
                    "CREATE_PLAYLIST",
                    "ADD_TO_PLAYLIST",
                    "REMOVE_FROM_PLAYLIST",
                    "PLAY_TRACK",
                    "ADD_TO_QUEUE",
                    "SET_CATEGORY",
                    "TOGGLE_FAVORITE",
                    "SET_UI_MOD",
                    "SET_LIGHT_MODE",
                    "OPEN_PLAYLIST",
                    "NONE"
                ),
                description = "Acción a ejecutar en Localify"
            ),
            "playlistId" to Schema.integer(
                description = "ID numérico exacto de una playlist existente",
                nullable = true
            ),
            "playlistName" to Schema.string(
                description = "Nombre de la playlist a crear o buscar",
                nullable = true
            ),
            "description" to Schema.string(
                description = "Descripción breve opcional de la playlist",
                nullable = true
            ),
            "trackIds" to Schema.array(
                items = Schema.integer(),
                description = "Lista de IDs numéricos reales de pistas de la biblioteca",
                nullable = true
            ),
            "trackId" to Schema.integer(
                description = "ID numérico real de una sola pista",
                nullable = true
            ),
            "audioOnly" to Schema.boolean(
                description = "true para reproducir video en modo solo audio",
                nullable = true
            ),
            "category" to Schema.string(
                description = "Categoría destino: MUSIC, VIDEO o PODCAST",
                nullable = true
            ),
            "uiMod" to Schema.string(
                description = "Mod visual: neon, night, material_you o glass",
                nullable = true
            ),
            "lightMode" to Schema.boolean(
                description = "true para activar Modo Claro, false para modo oscuro",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "playlistId",
            "playlistName",
            "description",
            "trackIds",
            "trackId",
            "audioOnly",
            "category",
            "uiMod",
            "lightMode"
        )
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Respuesta conversacional en español para el usuario"
            ),
            "actions" to Schema.array(
                items = actionSchema,
                description = "Lista de acciones concretas a ejecutar sobre Localify"
            )
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@LocalifyAiRepository.responseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen rejects ThinkingLevel.MINIMAL with HTTP 400; use LOW.
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()

    fun clearHistory() {
        chatHistory.clear()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun sendMessage(
        userPrompt: String,
        snapshot: LocalifyLibrarySnapshot
    ): AiStructuredResponse {
        val contextualPrompt = buildContextualPrompt(userPrompt, snapshot)
        val historySnapshot = chatHistory.takeLast(MAX_HISTORY_TURNS * 2).toList()

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = historySnapshot)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("La IA devolvió una respuesta vacía.")
        }

        val parsed = parseStructuredResponse(rawJson)

        // Store compact conversational turns in history (without bloating with huge track lists)
        chatHistory.add(content("user") { text(userPrompt) })
        chatHistory.add(content("model") { text(rawJson) })
        if (chatHistory.size > MAX_HISTORY_TURNS * 2) {
            val overflow = chatHistory.size - MAX_HISTORY_TURNS * 2
            repeat(overflow) { chatHistory.removeAt(0) }
        }

        return parsed
    }

    private fun buildContextualPrompt(
        userPrompt: String,
        snapshot: LocalifyLibrarySnapshot
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Solicitud del usuario:")
        sb.appendLine(userPrompt.trim())
        sb.appendLine()
        sb.appendLine("Estado actual de Localify:")
        sb.appendLine("- Total archivos: ${snapshot.tracks.size}")
        sb.appendLine("- Favoritos: ${snapshot.tracks.count { it.isFavorite }}")
        sb.appendLine("- Carpetas vinculadas: ${snapshot.linkedFolderCount}")
        sb.appendLine("- Mod activo: ${snapshot.activeMod.id} (${snapshot.activeMod.label}) | Modo Claro: ${snapshot.isLightMode}")
        sb.appendLine("- Audio con otras apps/juegos (Roblox): ${snapshot.mixWithOtherApps} | Bucle pista actual: ${snapshot.loopCurrentTrack}")
        val currentTrack = snapshot.tracks.firstOrNull { it.id == snapshot.currentTrackId }
        if (currentTrack != null) {
            sb.appendLine("- Pista actual: id=${currentTrack.id} «${currentTrack.title}» (${if (snapshot.isPlaying) "reproduciendo" else "en pausa"})")
        }

        val manualPlaylists = snapshot.playlists.filter { !it.isDynamic }.take(MAX_PLAYLISTS_IN_CONTEXT)
        sb.appendLine()
        sb.appendLine("Playlists del usuario (${manualPlaylists.size}):")
        if (manualPlaylists.isEmpty()) {
            sb.appendLine("(Ninguna playlist creada aún)")
        } else {
            manualPlaylists.forEach { pl ->
                val sampleIds = pl.tracks.take(30).joinToString(",") { it.id.toString() }
                sb.appendLine("- id=${pl.entity.id} | nombre=\"${pl.entity.name}\" | pistas=${pl.tracks.size} | trackIds=[$sampleIds]")
            }
        }

        val listedTracks = snapshot.tracks.take(MAX_TRACKS_IN_CONTEXT)
        sb.appendLine()
        sb.appendLine("Biblioteca local (${listedTracks.size} de ${snapshot.tracks.size}):")
        if (listedTracks.isEmpty()) {
            sb.appendLine("(Biblioteca vacía)")
        } else {
            sb.appendLine("Formato: id | título | artista | categoría | duración | fav | carpeta")
            listedTracks.forEach { t ->
                val favTag = if (t.isFavorite) "FAV" else "-"
                val dur = FormatUtils.formatDuration(t.durationMs)
                val cleanTitle = t.title.replace("\n", " ").take(60)
                val cleanArtist = t.artist.replace("\n", " ").take(40)
                val cleanFolder = t.folderName.replace("\n", " ").take(30)
                sb.appendLine("${t.id} | $cleanTitle | $cleanArtist | ${t.category.id} | $dur | $favTag | $cleanFolder")
            }
            if (snapshot.tracks.size > MAX_TRACKS_IN_CONTEXT) {
                sb.appendLine("... (${snapshot.tracks.size - MAX_TRACKS_IN_CONTEXT} pistas adicionales omitidas por brevedad)")
            }
        }

        return sb.toString()
    }

    private fun parseStructuredResponse(rawJson: String): AiStructuredResponse {
        val root = JSONObject(rawJson)
        val reply = root.optString("reply").trim().ifBlank { "Listo." }
        val actionsArray = root.optJSONArray("actions") ?: JSONArray()
        val actions = mutableListOf<AiPlannedAction>()

        for (i in 0 until actionsArray.length()) {
            val obj = actionsArray.optJSONObject(i) ?: continue
            val type = AiActionType.fromName(obj.optString("type"))
            if (type == AiActionType.NONE) continue

            val playlistId = if (obj.has("playlistId") && !obj.isNull("playlistId")) obj.optLong("playlistId") else null
            val playlistName = obj.optNullableString("playlistName")
            val description = obj.optNullableString("description")
            val trackId = if (obj.has("trackId") && !obj.isNull("trackId")) obj.optLong("trackId") else null
            val audioOnly = if (obj.has("audioOnly") && !obj.isNull("audioOnly")) obj.optBoolean("audioOnly") else null
            val lightMode = if (obj.has("lightMode") && !obj.isNull("lightMode")) obj.optBoolean("lightMode") else null
            val category = obj.optNullableString("category")?.let { raw ->
                MediaCategory.entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }
            }
            val uiMod = obj.optNullableString("uiMod")?.let { raw ->
                UiMod.entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
            }

            val ids = mutableListOf<Long>()
            val idsArray = obj.optJSONArray("trackIds")
            if (idsArray != null) {
                for (j in 0 until idsArray.length()) {
                    val v = idsArray.optLong(j, -1L)
                    if (v > 0L) ids.add(v)
                }
            }

            actions.add(
                AiPlannedAction(
                    type = type,
                    playlistId = playlistId,
                    playlistName = playlistName,
                    description = description,
                    trackIds = ids.distinct(),
                    trackId = trackId,
                    audioOnly = audioOnly,
                    category = category,
                    uiMod = uiMod,
                    lightMode = lightMode
                )
            )
        }

        return AiStructuredResponse(reply = reply, actions = actions)
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() }
    }
}
