package com.kirill.musiclibrary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirill.musiclibrary.AppContainer
import com.kirill.musiclibrary.data.AppSettings
import com.kirill.musiclibrary.data.Catalogue
import com.kirill.musiclibrary.data.SettingsRepository
import com.kirill.musiclibrary.data.ThemeMode
import com.kirill.musiclibrary.domain.LibraryRepository
import com.kirill.musiclibrary.domain.LibraryUiState
import com.kirill.musiclibrary.domain.RefreshState
import com.kirill.musiclibrary.domain.model.Lyric
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Single ViewModel for the read-only app: library graph, refresh state, and user settings. */
class AppViewModel(
    private val repository: LibraryRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val libraryState: StateFlow<LibraryUiState> = repository.state

    val refreshState: StateFlow<RefreshState> = repository.refreshState

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    val currentSettings: AppSettings get() = settings.value

    init {
        viewModelScope.launch {
            repository.load()
            // Foreground-only periodic refresh: one loop while the ViewModel is alive.
            while (true) {
                delay(Catalogue.REFRESH_INTERVAL_MS)
                repository.refresh()
            }
        }
    }

    suspend fun lyric(trackId: String): Lyric? = repository.lyric(trackId)

    /** Manual "Update library" entry point (Settings). */
    fun refreshLibrary() {
        viewModelScope.launch { repository.refresh() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                AppViewModel(container.libraryRepository, container.settingsRepository)
            }
        }
    }
}
