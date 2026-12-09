package com.wearingdrape.app.ui.outfits

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wearingdrape.app.WearingDrapeApp
import com.wearingdrape.app.data.OutfitRepository
import com.wearingdrape.app.data.SavedOutfit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OutfitsViewModel(private val repository: OutfitRepository) : ViewModel() {

    private val _onlyFavorites = MutableStateFlow(false)
    val onlyFavorites: StateFlow<Boolean> = _onlyFavorites.asStateFlow()

    private val _selectedOutfit = MutableStateFlow<SavedOutfit?>(null)
    val selectedOutfit: StateFlow<SavedOutfit?> = _selectedOutfit.asStateFlow()

    val outfits: StateFlow<List<SavedOutfit>> =
        combine(repository.observeOutfits(), _onlyFavorites) { list, favOnly ->
            if (favOnly) list.filter { it.isFavorite } else list
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalCount: StateFlow<Int> =
        repository.observeOutfits()
            .combine(_onlyFavorites) { list, _ -> list.size }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setOnlyFavorites(onlyFav: Boolean) {
        _onlyFavorites.value = onlyFav
    }

    fun selectOutfit(outfit: SavedOutfit) {
        _selectedOutfit.value = outfit
    }

    fun dismissDetail() {
        _selectedOutfit.value = null
    }

    fun toggleFavorite(outfit: SavedOutfit) {
        viewModelScope.launch {
            repository.toggleFavorite(outfit.id, outfit.isFavorite)
            if (_selectedOutfit.value?.id == outfit.id) {
                _selectedOutfit.value = outfit.copy(isFavorite = !outfit.isFavorite)
            }
        }
    }

    fun deleteOutfit(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.delete(id)
            if (_selectedOutfit.value?.id == id) {
                _selectedOutfit.value = null
            }
            onDeleted()
        }
    }

    fun photoFile(relativePath: String?) = repository.photoFile(relativePath)

    companion object {
        fun factory(app: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val repo = (app as WearingDrapeApp).outfitRepository
                    return OutfitsViewModel(repo) as T
                }
            }
    }
}
