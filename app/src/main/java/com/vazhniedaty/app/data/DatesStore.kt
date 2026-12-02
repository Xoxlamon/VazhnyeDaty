package com.vazhniedaty.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Единственное объявление DataStore на всё приложение.
 *
 * И экран, и виджет на главном экране читают один и тот же файл. Второе
 * объявление preferencesDataStore на том же имени упало бы с
 * «multiple DataStores active for the same file», поэтому здесь один экземпляр,
 * и он вынесен отдельно от расчётов: чистая логика (DatesCore.kt) остаётся
 * тестируемой без Android.
 */
internal val Context.dataStore: DataStore<Preferences> by
    preferencesDataStore(name = "important_dates_store")

internal val datesKey = stringPreferencesKey("dates_json")
internal val darkThemeKey = booleanPreferencesKey("dark_theme")

/** Чтение списка дат из DataStore. Используется и экраном, и виджетом. */
internal object DatesRepository {

    /** Снимок состояния приложения: даты и выбранная в приложении тема. */
    data class Snapshot(val dates: List<ImportantDate>, val darkTheme: Boolean)

    /** Асинхронное чтение — для Compose и корутин. */
    suspend fun read(context: Context): List<ImportantDate> =
        decodeDates(context.dataStore.data.first()[datesKey])

    /**
     * Синхронное чтение — для виджета: AppWidgetProvider отдаёт RemoteViews
     * только синхронно, поэтому читаем в отдельном потоке и ждём результат.
     */
    fun readBlocking(context: Context): List<ImportantDate> =
        runCatching { runBlocking { read(context) } }.getOrDefault(emptyList())

    /** Даты и тема за одно чтение — для виджета. */
    fun snapshotBlocking(context: Context): Snapshot = runCatching {
        runBlocking {
            val prefs = context.dataStore.data.first()
            Snapshot(decodeDates(prefs[datesKey]), prefs[darkThemeKey] ?: false)
        }
    }.getOrDefault(Snapshot(emptyList(), false))
}
