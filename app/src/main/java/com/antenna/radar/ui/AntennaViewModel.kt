package com.antenna.radar.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antenna.radar.data.AntennaDatabase
import com.antenna.radar.data.GeminiAnalyzer
import com.antenna.radar.data.ScientificApiClient
import com.antenna.radar.model.AntennaPaper
import com.antenna.radar.model.YearlyCount
import com.antenna.radar.worker.DigestWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AntennaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("antenna_radar_prefs", Context.MODE_PRIVATE)
    private val dao = AntennaDatabase.getInstance(application).paperDao()
    private val api = ScientificApiClient()
    private val gemini = GeminiAnalyzer()

    val savedPapers: StateFlow<List<AntennaPaper>> = dao.observeSavedPapers()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _searchResults = MutableStateFlow<List<AntennaPaper>>(emptyList())
    val searchResults: StateFlow<List<AntennaPaper>> = _searchResults.asStateFlow()

    private val _yearlyTrends = MutableStateFlow<List<YearlyCount>>(emptyList())
    val yearlyTrends: StateFlow<List<YearlyCount>> = _yearlyTrends.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _geminiApiKey = MutableStateFlow(prefs.getString("gemini_key", "") ?: "")
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _digestEnabled = MutableStateFlow(prefs.getBoolean("digest_enabled", false))
    val digestEnabled: StateFlow<Boolean> = _digestEnabled.asStateFlow()

    fun search(
        query: String,
        yearFrom: Int,
        yearTo: Int,
        useOpenAlex: Boolean,
        useArxiv: Boolean,
        useCrossref: Boolean
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _statusMessage.value = null
            try {
                val combined = mutableListOf<AntennaPaper>()
                if (useOpenAlex) {
                    val (oaPapers, trends) = api.searchOpenAlex(query, yearFrom, yearTo)
                    combined.addAll(oaPapers)
                    _yearlyTrends.value = trends
                }
                if (useArxiv) {
                    combined.addAll(api.searchArxiv(query))
                }
                if (useCrossref) {
                    combined.addAll(api.searchCrossref(query, yearFrom, yearTo))
                }
                _searchResults.value = combined.sortedByDescending { it.year }
                if (combined.isEmpty()) {
                    _statusMessage.value = "Публикации по запросу не найдены. Попробуйте изменить фильтры."
                }
            } catch (e: Exception) {
                _statusMessage.value = "Ошибка сети: ${e.localizedMessage ?: "проверьте подключение"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun analyzeAndSave(paper: AntennaPaper) {
        viewModelScope.launch {
            _isLoading.value = true
            val enriched = gemini.analyzePaper(_geminiApiKey.value, paper)
            dao.upsertPaper(enriched)
            _searchResults.value = _searchResults.value.map { if (it.id == paper.id) enriched else it }
            _isLoading.value = false
            _statusMessage.value = "Сохранено в базу: ${enriched.title.take(40)}..."
        }
    }

    fun deleteSaved(paper: AntennaPaper) {
        viewModelScope.launch {
            dao.deletePaper(paper)
        }
    }

    fun saveApiKey(key: String) {
        _geminiApiKey.value = key.trim()
        prefs.edit().putString("gemini_key", key.trim()).apply()
        _statusMessage.value = "Ключ Gemini API сохранён"
    }

    fun toggleDigest(enabled: Boolean) {
        _digestEnabled.value = enabled
        prefs.edit().putBoolean("digest_enabled", enabled).apply()
        val ctx = getApplication<Application>()
        if (enabled) DigestWorker.schedule(ctx, 1L) else DigestWorker.cancel(ctx)
    }
}
