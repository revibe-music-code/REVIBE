/*
 * Copyright (C) 2026 HYO / REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.utils

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app language chosen on first-run (2.0): pt-BR, en or es.
 *
 * Two stores on purpose. The DataStore key (AppLocaleKey) is the backed-up, user-visible
 * preference written by the setup page. This SharedPreferences mirror exists because
 * [android.app.Activity.attachBaseContext] runs before any Compose/DataStore collection
 * exists, and it is the one place a per-app locale can still be applied to the resources
 * every screen reads. The setup page writes both, then recreates the activity.
 */
object RevibeLocale {

    private const val PREFS = "revibe_locale_override"
    private const val KEY_TAG = "tag"

    val supportedTags = listOf("pt-BR", "en", "es")

    fun normalize(tag: String?): String? {
        if (tag.isNullOrBlank()) return null
        supportedTags.firstOrNull { it.equals(tag, ignoreCase = true) }?.let { return it }
        return when (Locale.forLanguageTag(tag).language.lowercase()) {
            "pt" -> "pt-BR"
            "es" -> "es"
            "en" -> "en"
            else -> null
        }
    }

    fun storedTag(context: Context): String? =
        normalize(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TAG, null))

    fun save(context: Context, tag: String?) {
        val normalized = normalize(tag)
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (normalized == null) editor.remove(KEY_TAG) else editor.putString(KEY_TAG, normalized)
        editor.apply()
    }

    /** The setup page's pre-selection: the system language mapped onto a supported tag. */
    fun defaultTagFor(locale: Locale = Locale.getDefault()): String =
        when (locale.language.lowercase()) {
            "pt" -> "pt-BR"
            "es" -> "es"
            else -> "en"
        }

    /** Wraps [base] with the stored locale, or returns it untouched when none was chosen. */
    fun wrap(base: Context): Context {
        val tag = storedTag(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
