/*
 * Copyright (C) 2026 HYO / REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.lyrics

import android.content.Context
import com.dd3boh.outertune.utils.RevibeLocale
import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device translation of lyric lines (2.0 stage 2), applied only as a view over the
 * lyrics the providers already returned: the caller swaps each line's text 1:1 and keeps
 * every original timestamp, so sync and tap-to-seek are untouched.
 *
 * Engine: ML Kit Translate. It downloads one on-device model per language pair on first
 * use (needs Google Play services and, for that first download, a network connection);
 * afterwards translation is fully offline and never touches the music player. There is
 * no maintained Bergamot Android artifact — see gradle/libs.versions.toml.
 *
 * Cache: one file per (song, source, target, source-text hash) under
 * `filesDir/lyrics-translations/`, so a song is translated at most once per language
 * pair and a changed lyric text invalidates by hash. Failures are returned, never thrown
 * into playback: the view shows them and keeps the original lyrics.
 */
object LyricsTranslation {

    /** ML Kit's primary-subtag code for an app language tag ("pt-BR" -> "pt"). */
    fun targetCodeFor(tag: String?): String =
        (RevibeLocale.normalize(tag) ?: "en").substringBefore("-").lowercase()

    /**
     * Translates [lines] into the language of [targetTag] (BCP-47 from RevibeLocale).
     * The result has the same size and order; blank lines pass through. When the detected
     * source already is the target, the input is returned unchanged.
     */
    suspend fun translate(
        context: Context,
        songId: String,
        lines: List<String>,
        targetTag: String?,
    ): Result<List<String>> = runCatching {
        val target = targetCodeFor(targetTag)
        val sample = lines.filter { it.isNotBlank() }.take(16).joinToString(" ").take(800)
        val source = detectSource(sample) ?: "en"
        if (source == target) return@runCatching lines

        val cache = cacheFile(context, songId, source, target, lines)
        readCache(cache, lines.size)?.let { return@runCatching it }

        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build()
        )
        try {
            translator.downloadModelIfNeeded().awaitResult()
            val translated = lines.map { line ->
                if (line.isBlank()) line else translator.translate(line).awaitResult()
            }
            writeCache(cache, source, target, translated)
            translated
        } finally {
            translator.close()
        }
    }

    private suspend fun detectSource(text: String): String? {
        if (text.isBlank()) return null
        val identified = runCatching {
            val client = LanguageIdentification.getClient()
            try {
                client.identifyLanguage(text).awaitResult()
            } finally {
                client.close()
            }
        }.getOrNull()
        normalizeDetected(identified)?.let { return it }
        return scriptHeuristic(text)
    }

    private fun normalizeDetected(tag: String?): String? {
        val lower = tag?.lowercase()?.trim() ?: return null
        if (lower.isEmpty() || lower == "und") return null
        if (lower.startsWith("zh") || lower.startsWith("yue")) return "zh"
        return lower.substringBefore("-").substringBefore("_").takeIf { it.length == 2 }
    }

    /** Last-resort detection by writing system, for scripts ML Kit leaves undetermined. */
    private fun scriptHeuristic(text: String): String? {
        for (ch in text) {
            if (!Character.isLetter(ch)) continue
            return when (Character.UnicodeBlock.of(ch)) {
                Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS,
                Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS -> "zh"
                Character.UnicodeBlock.HIRAGANA,
                Character.UnicodeBlock.KATAKANA -> "ja"
                Character.UnicodeBlock.HANGUL_SYLLABLES,
                Character.UnicodeBlock.HANGUL_JAMO -> "ko"
                Character.UnicodeBlock.CYRILLIC -> "ru"
                Character.UnicodeBlock.ARABIC -> "ar"
                Character.UnicodeBlock.HEBREW -> "he"
                Character.UnicodeBlock.DEVANAGARI -> "hi"
                Character.UnicodeBlock.THAI -> "th"
                Character.UnicodeBlock.GREEK -> "el"
                else -> null
            }
        }
        return null
    }

    private fun cacheFile(context: Context, songId: String, source: String, target: String, lines: List<String>): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$songId|$source|$target|${lines.joinToString("\n")}".toByteArray(Charsets.UTF_8))
        val key = digest.joinToString("") { "%02x".format(it) }.take(40)
        val dir = File(context.filesDir, "lyrics-translations").apply { mkdirs() }
        return File(dir, "${key}_${source}_$target.txt")
    }

    private fun readCache(file: File, expectedLines: Int): List<String>? = runCatching {
        if (!file.isFile) return null
        val stored = file.readLines(Charsets.UTF_8)
        // First line is the "src>dst:count" header; the rest must line up 1:1 or the
        // cache is stale (a provider returned different lyrics for the same song).
        val body = stored.drop(1)
        if (stored.isEmpty() || body.size != expectedLines) null else body
    }.getOrNull()

    private fun writeCache(file: File, source: String, target: String, lines: List<String>) {
        runCatching {
            file.writeText(buildString {
                append("$source>$target:${lines.size}\n")
                append(lines.joinToString("\n"))
            }, Charsets.UTF_8)
        }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
    addOnFailureListener { error -> if (cont.isActive) cont.resumeWithException(error) }
}
