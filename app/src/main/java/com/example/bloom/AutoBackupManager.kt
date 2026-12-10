package com.example.bloom

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.time.LocalDate

/**
 * Sauvegarde automatique hebdomadaire.
 *
 * Une fois par semaine (au lancement de l'app), l'export complet est écrit dans
 * Téléchargements/Bloom Nutrition/bloom_auto_AAAA-MM-JJ.json. Seules les [KEEP_COUNT] copies
 * les plus récentes sont gardées : environ 200 Ko chacune, donc moins d'1 Mo au total.
 * Le fichier se restaure avec l'import habituel (coller le JSON dans l'app).
 */
object AutoBackupManager {
    private const val PREFS = "bloom_auto_backup"
    private const val KEY_LAST_DATE = "last_backup_date"
    private const val INTERVAL_DAYS = 7L
    const val KEEP_COUNT = 3
    private const val FOLDER = "Bloom Nutrition"
    private const val PREFIX = "bloom_auto_"

    private val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER/"

    /** À appeler hors du thread principal. Ne fait rien si la dernière copie a moins de 7 jours. */
    fun runIfDue(context: Context, today: LocalDate = LocalDate.now()) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getString(KEY_LAST_DATE, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (!isDue(last, today)) return
        try {
            writeBackup(context, today)
            prefs.edit().putString(KEY_LAST_DATE, today.toString()).apply()
            pruneOldBackups(context)
        } catch (_: Exception) {
            // Sauvegarde ratée (stockage plein...) : on réessaiera au prochain lancement.
        }
    }

    fun isDue(last: LocalDate?, today: LocalDate): Boolean =
        last == null || !last.plusDays(INTERVAL_DAYS).isAfter(today)

    /** Noms de fichiers à supprimer pour n'en garder que [keep] (les plus récents). */
    fun namesToPrune(names: List<String>, keep: Int = KEEP_COUNT): List<String> =
        names.filter { it.startsWith(PREFIX) && it.endsWith(".json") }
            .sortedDescending() // AAAA-MM-JJ : l'ordre alphabétique est l'ordre chronologique
            .drop(keep)

    private fun writeBackup(context: Context, today: LocalDate) {
        val resolver = context.contentResolver
        val name = "$PREFIX$today.json"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("insert failed")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(AppStorageManager.exportFullBackupJson(context).toByteArray(Charsets.UTF_8))
            } ?: error("no stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private fun pruneOldBackups(context: Context) {
        val resolver = context.contentResolver
        val found = mutableMapOf<String, Long>()
        // Android ne liste ici que les fichiers créés par Bloom : rien d'autre ne peut être touché.
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
            "${MediaStore.Downloads.RELATIVE_PATH} = ?",
            arrayOf(relativePath),
            null
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            while (c.moveToNext()) found[c.getString(nameCol)] = c.getLong(idCol)
        }
        namesToPrune(found.keys.toList()).forEach { n ->
            val id = found[n] ?: return@forEach
            resolver.delete(ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id), null, null)
        }
    }
}
