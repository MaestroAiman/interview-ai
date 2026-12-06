package com.pfa.interview.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

private val Context.aiProviderDataStore: DataStore<Preferences> by preferencesDataStore(name = "ai_provider_prefs")

@Singleton
class AiProviderPreference @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val AI_PROVIDER_KEY = stringPreferencesKey("ai_provider")
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Kept in sync with the DataStore so request interceptors can read the
    // provider synchronously instead of blocking the calling thread on disk I/O.
    @Volatile private var cachedProvider: String = "ollama"

    val aiProvider: Flow<String> = context.aiProviderDataStore.data
        .map { it[AI_PROVIDER_KEY] ?: "ollama" }

    init {
        aiProvider.onEach { cachedProvider = it }.launchIn(cacheScope)
    }

    fun getCachedProvider(): String = cachedProvider

    suspend fun setAiProvider(provider: String) {
        context.aiProviderDataStore.edit { it[AI_PROVIDER_KEY] = provider }
        cachedProvider = provider
    }
}
