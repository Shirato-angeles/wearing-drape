package com.wearingdrape.app.ui.closet

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wearingdrape.app.WearingDrapeApp
import com.wearingdrape.app.data.Garment
import com.wearingdrape.app.data.GarmentGeneral
import com.wearingdrape.app.data.GarmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Estado UDF de la pantalla Closet. */
sealed interface ClosetListUiState {
    data object Empty : ClosetListUiState
    data class Content(
        val items: List<Garment>,
        val totalCount: Int,
        val countsByGeneral: Map<GarmentGeneral, Int>,
    ) : ClosetListUiState
}

class ClosetListViewModel(private val repository: GarmentRepository) : ViewModel() {
    /** Tab activo: null = Todas, otro = solo ese grupo (US1-A4). */
    private val _selectedTab = MutableStateFlow<GarmentGeneral?>(null)
    val selectedTab: StateFlow<GarmentGeneral?> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGarment = MutableStateFlow<Garment?>(null)
    val selectedGarment: StateFlow<Garment?> = _selectedGarment.asStateFlow()

    val uiState: StateFlow<ClosetListUiState> =
        combine(
            repository.observeGarments(),
            _selectedTab,
            _searchQuery,
        ) { list, tab, query ->
            val counts = GarmentGeneral.entries.associateWith { general ->
                list.count { it.generalKey == general.key }
            }
            val byTab = if (tab == null) list else list.filter { it.generalKey == tab.key }
            val trimmed = query.trim().lowercase()
            val filtered = if (trimmed.isEmpty()) {
                byTab
            } else {
                byTab.filter { g ->
                    g.name.lowercase().contains(trimmed) ||
                        g.specific.lowercase().contains(trimmed) ||
                        g.fit.orEmpty().lowercase().contains(trimmed) ||
                        g.notes.lowercase().contains(trimmed)
                }
            }
            if (list.isEmpty() || filtered.isEmpty()) {
                ClosetListUiState.Empty
            } else {
                ClosetListUiState.Content(
                    items = filtered,
                    totalCount = list.size,
                    countsByGeneral = counts,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClosetListUiState.Empty)

    /** Total sin filtros para mostrar en el header incluso cuando un filtro queda vacío. */
    val allGarmentsCount: StateFlow<Int> =
        repository.observeGarments()
            .combine(_selectedTab) { list, _ -> list.size }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun onTabSelected(general: GarmentGeneral?) {
        _selectedTab.value = general
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onGarmentClick(garment: Garment) {
        _selectedGarment.value = garment
    }

    fun onDismissDetail() {
        _selectedGarment.value = null
    }

    fun deleteGarment(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.delete(id)
            _selectedGarment.value = null
            onDeleted()
        }
    }

    fun photoFile(relativePath: String?) = repository.photoFile(relativePath)

    companion object {
        fun factory(app: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val repo = (app as WearingDrapeApp).garmentRepository
                    return ClosetListViewModel(repo) as T
                }
            }
    }
}
