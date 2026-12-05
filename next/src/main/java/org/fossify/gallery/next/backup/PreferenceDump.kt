package org.fossify.gallery.next.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val PREFERENCE_DUMP_SCHEMA = 1

@Serializable
data class PreferenceDump(
    val schemaVersion: Int = PREFERENCE_DUMP_SCHEMA,
    val strings: Map<String, String> = emptyMap(),
    val booleans: Map<String, Boolean> = emptyMap(),
    val ints: Map<String, Int> = emptyMap(),
    val longs: Map<String, Long> = emptyMap(),
    val floats: Map<String, Float> = emptyMap(),
    val doubles: Map<String, Double> = emptyMap(),
    val stringSets: Map<String, List<String>> = emptyMap(),
) {
    fun keyCount(): Int =
        strings.size + booleans.size + ints.size + longs.size +
            floats.size + doubles.size + stringSets.size
}

internal val PreferenceDumpJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

fun emptyPreferenceDumpJson(): String =
    PreferenceDumpJson.encodeToString(PreferenceDump.serializer(), PreferenceDump())

fun parsePreferenceDump(json: String): PreferenceDump {
    val dump = try {
        PreferenceDumpJson.decodeFromString(PreferenceDump.serializer(), json)
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "preference json")
    }
    if (dump.schemaVersion != PREFERENCE_DUMP_SCHEMA) {
        throw BackupCorruptException("preference schema")
    }
    return dump
}

fun Preferences.toPreferenceDump(): PreferenceDump {
    val strings = linkedMapOf<String, String>()
    val booleans = linkedMapOf<String, Boolean>()
    val ints = linkedMapOf<String, Int>()
    val longs = linkedMapOf<String, Long>()
    val floats = linkedMapOf<String, Float>()
    val doubles = linkedMapOf<String, Double>()
    val stringSets = linkedMapOf<String, List<String>>()
    for ((key, value) in asMap()) {
        when (value) {
            is String -> strings[key.name] = value
            is Boolean -> booleans[key.name] = value
            is Int -> ints[key.name] = value
            is Long -> longs[key.name] = value
            is Float -> floats[key.name] = value
            is Double -> doubles[key.name] = value
            is Set<*> -> stringSets[key.name] = value.filterIsInstance<String>().sorted()
        }
    }
    return PreferenceDump(
        strings = strings,
        booleans = booleans,
        ints = ints,
        longs = longs,
        floats = floats,
        doubles = doubles,
        stringSets = stringSets,
    )
}

fun MutablePreferences.applyPreferenceDump(dump: PreferenceDump) {
    clear()
    dump.strings.forEach { (key, value) -> this[stringPreferencesKey(key)] = value }
    dump.booleans.forEach { (key, value) -> this[booleanPreferencesKey(key)] = value }
    dump.ints.forEach { (key, value) -> this[intPreferencesKey(key)] = value }
    dump.longs.forEach { (key, value) -> this[longPreferencesKey(key)] = value }
    dump.floats.forEach { (key, value) -> this[floatPreferencesKey(key)] = value }
    dump.doubles.forEach { (key, value) -> this[doublePreferencesKey(key)] = value }
    dump.stringSets.forEach { (key, value) ->
        this[stringSetPreferencesKey(key)] = value.toSet()
    }
}

suspend fun DataStore<Preferences>.exportPreferenceDump(): PreferenceDump =
    data.first().toPreferenceDump()

suspend fun DataStore<Preferences>.exportPreferenceJson(): String =
    PreferenceDumpJson.encodeToString(PreferenceDump.serializer(), exportPreferenceDump())

suspend fun DataStore<Preferences>.importPreferenceDump(dump: PreferenceDump) {
    if (dump.schemaVersion != PREFERENCE_DUMP_SCHEMA) {
        throw BackupCorruptException("preference schema")
    }
    edit { prefs -> prefs.applyPreferenceDump(dump) }
}
