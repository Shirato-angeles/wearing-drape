package com.wearingdrape.app.ui.stylist

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wearingdrape.app.WearingDrapeApp
import com.wearingdrape.app.data.FilePhotoDataSource
import com.wearingdrape.app.data.Garment
import com.wearingdrape.app.data.GarmentGeneral
import com.wearingdrape.app.data.GarmentRepository
import com.wearingdrape.app.data.OutfitGenerationRequest
import com.wearingdrape.app.data.OutfitOccasion
import com.wearingdrape.app.data.OutfitRepository
import com.wearingdrape.app.data.QuickCapturePiece
import com.wearingdrape.app.data.SaveResult
import com.wearingdrape.app.data.SuggestedOutfit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StylistMode {
    CLOSET_PICK,
    QUICK_PHOTO,
}

data class StylistUiState(
    val mode: StylistMode = StylistMode.CLOSET_PICK,
    val occasion: OutfitOccasion = OutfitOccasion.CASUAL,
    val stylePrompt: String = "",
    val selectedAnchorIds: Set<Long> = emptySet(),
    // Modo foto rápida
    val quickPhotoUri: Uri? = null,
    val quickGeneralKey: String? = GarmentGeneral.SUPERIOR.key,
    val quickSpecific: String = "camiseta",
    val quickColor: String = "#FFFFFF",
    val quickFit: String = "",
    val saveQuickToCloset: Boolean = false,
    val quickName: String = "",
    val quickError: String? = null,
    // Resultado
    val isGenerating: Boolean = false,
    val isSavingLook: Boolean = false,
    val variationSeed: Int = 0,
    val suggestion: SuggestedOutfit? = null,
    val swapSlotTarget: GarmentGeneral? = null,
    val snackbarMessage: String? = null,
)

class StylistViewModel(
    private val garmentRepository: GarmentRepository,
    private val outfitRepository: OutfitRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StylistUiState())
    val uiState: StateFlow<StylistUiState> = _uiState.asStateFlow()

    val closetGarments: StateFlow<List<Garment>> =
        garmentRepository.observeGarments()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val colorOptions: List<String> get() = garmentRepository.colorOptions

    fun specificsForQuickGeneral(generalKey: String?): List<String> {
        val general = GarmentGeneral.fromKey(generalKey) ?: return emptyList()
        return garmentRepository.specificsByGeneral[general] ?: emptyList()
    }

    fun fitsForQuickGeneral(generalKey: String?): List<String> {
        val general = GarmentGeneral.fromKey(generalKey) ?: return emptyList()
        return garmentRepository.fitsByGeneral[general] ?: emptyList()
    }

    fun createCameraCaptureUri(): Uri = garmentRepository.createCameraCaptureUri()

    fun photoFile(relativePath: String?) = garmentRepository.photoFile(relativePath)

    fun preselectAnchorGarment(garmentId: Long) {
        _uiState.update {
            it.copy(
                mode = StylistMode.CLOSET_PICK,
                selectedAnchorIds = it.selectedAnchorIds + garmentId,
            )
        }
    }

    fun onModeChange(mode: StylistMode) = _uiState.update {
        it.copy(mode = mode, quickError = null)
    }

    fun onOccasionSelected(occasion: OutfitOccasion) = _uiState.update {
        it.copy(occasion = occasion)
    }

    fun onStylePromptChange(prompt: String) = _uiState.update {
        it.copy(stylePrompt = prompt.take(160))
    }

    fun onToggleAnchorGarment(garment: Garment) {
        _uiState.update { state ->
            val current = state.selectedAnchorIds.toMutableSet()
            if (garment.id in current) {
                current.remove(garment.id)
            } else {
                // Máximo 1 prenda ancla por categoría para evitar colisiones
                val all = closetGarments.value.associateBy { it.id }
                current.removeAll { id -> all[id]?.generalKey == garment.generalKey }
                current.add(garment.id)
            }
            state.copy(selectedAnchorIds = current)
        }
    }

    fun onClearAnchors() = _uiState.update { it.copy(selectedAnchorIds = emptySet()) }

    fun onQuickPhotoPicked(uri: Uri?) {
        if (uri == null) return
        when (val v = garmentRepository.validatePhoto(uri)) {
            is FilePhotoDataSource.Validation.Ok -> _uiState.update {
                it.copy(quickPhotoUri = uri, quickError = null)
            }
            is FilePhotoDataSource.Validation.Rejected -> _uiState.update {
                it.copy(quickError = v.message)
            }
        }
    }

    fun onQuickGeneralChange(generalKey: String) {
        val specifics = specificsForQuickGeneral(generalKey)
        val fits = fitsForQuickGeneral(generalKey)
        _uiState.update { state ->
            state.copy(
                quickGeneralKey = generalKey,
                quickSpecific = if (state.quickSpecific in specifics) state.quickSpecific else specifics.firstOrNull().orEmpty(),
                quickFit = if (fits.isEmpty() || state.quickFit in fits) state.quickFit else "",
                quickError = null,
            )
        }
    }

    fun onQuickSpecificChange(specific: String) = _uiState.update {
        it.copy(quickSpecific = specific, quickError = null)
    }

    fun onQuickColorChange(hex: String) = _uiState.update {
        it.copy(quickColor = hex, quickError = null)
    }

    fun onQuickFitChange(fit: String) = _uiState.update {
        it.copy(quickFit = fit)
    }

    fun onSaveQuickToClosetToggle(enabled: Boolean) = _uiState.update {
        it.copy(saveQuickToCloset = enabled)
    }

    fun onQuickNameChange(name: String) = _uiState.update {
        it.copy(quickName = name.take(60))
    }

    fun generateOutfit(incrementVariation: Boolean = false) {
        val state = _uiState.value
        if (state.isGenerating) return

        val quickPiece = if (state.mode == StylistMode.QUICK_PHOTO) {
            val uri = state.quickPhotoUri
            val generalKey = state.quickGeneralKey
            if (uri == null) {
                _uiState.update { it.copy(quickError = "Toma o elige una foto primero para combinarla.") }
                return
            }
            if (generalKey == null || state.quickSpecific.isBlank()) {
                _uiState.update { it.copy(quickError = "Elige el tipo de prenda de tu foto.") }
                return
            }
            QuickCapturePiece(
                generalKey = generalKey,
                specific = state.quickSpecific,
                color = state.quickColor,
                fit = state.quickFit.ifBlank { null },
                photoUri = uri,
            )
        } else {
            null
        }

        val nextSeed = if (incrementVariation) state.variationSeed + 1 else state.variationSeed
        _uiState.update {
            it.copy(
                isGenerating = true,
                variationSeed = nextSeed,
                quickError = null,
            )
        }

        viewModelScope.launch {
            delay(380)
            val request = OutfitGenerationRequest(
                occasion = state.occasion,
                anchorGarmentIds = if (state.mode == StylistMode.CLOSET_PICK) state.selectedAnchorIds else emptySet(),
                quickPiece = quickPiece,
                stylePrompt = state.stylePrompt,
                variationSeed = nextSeed,
            )
            val suggested = outfitRepository.generateOutfit(request, closetGarments.value)
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    suggestion = suggested,
                )
            }
        }
    }

    fun openSwapSlot(slot: GarmentGeneral) {
        _uiState.update { it.copy(swapSlotTarget = slot) }
    }

    fun dismissSwapSlot() {
        _uiState.update { it.copy(swapSlotTarget = null) }
    }

    fun swapSlotWith(slot: GarmentGeneral, garment: Garment) {
        _uiState.update { state ->
            val current = state.suggestion ?: return@update state
            val updated = when (slot) {
                GarmentGeneral.SUPERIOR -> current.copy(superior = garment, quickPiece = current.quickPiece?.takeIf { it.generalKey != slot.key })
                GarmentGeneral.INFERIOR -> current.copy(inferior = garment, quickPiece = current.quickPiece?.takeIf { it.generalKey != slot.key })
                GarmentGeneral.CALZADO -> current.copy(calzado = garment, quickPiece = current.quickPiece?.takeIf { it.generalKey != slot.key })
                GarmentGeneral.ACCESORIO -> current.copy(accesorio = garment, quickPiece = current.quickPiece?.takeIf { it.generalKey != slot.key })
            }
            state.copy(suggestion = updated, swapSlotTarget = null)
        }
    }

    fun saveCurrentOutfit() {
        val state = _uiState.value
        val suggestion = state.suggestion ?: return
        if (state.isSavingLook) return

        _uiState.update { it.copy(isSavingLook = true) }
        viewModelScope.launch {
            var finalSuggestion = suggestion
            val quick = suggestion.quickPiece
            if (quick != null && state.saveQuickToCloset) {
                val resolvedName = state.quickName.trim().ifEmpty {
                    quick.specific.replaceFirstChar { it.uppercase() }
                }
                val saveRes = garmentRepository.save(
                    name = resolvedName,
                    generalKey = quick.generalKey,
                    specific = quick.specific,
                    color = quick.color,
                    fit = quick.fit,
                    notes = "Agregada desde Estudio IA",
                    photoUri = quick.photoUri,
                )
                if (saveRes is SaveResult.Ok) {
                    val savedGarment = closetGarments.value.firstOrNull { it.id == saveRes.id }
                        ?: Garment(
                            id = saveRes.id,
                            name = resolvedName,
                            generalKey = quick.generalKey,
                            specific = quick.specific,
                            color = quick.color,
                            fit = quick.fit,
                            notes = "Agregada desde Estudio IA",
                            photoPath = null,
                            createdAt = System.currentTimeMillis(),
                        )
                    finalSuggestion = when (GarmentGeneral.fromKey(quick.generalKey)) {
                        GarmentGeneral.SUPERIOR -> suggestion.copy(superior = savedGarment, quickPiece = null)
                        GarmentGeneral.INFERIOR -> suggestion.copy(inferior = savedGarment, quickPiece = null)
                        GarmentGeneral.CALZADO -> suggestion.copy(calzado = savedGarment, quickPiece = null)
                        GarmentGeneral.ACCESORIO -> suggestion.copy(accesorio = savedGarment, quickPiece = null)
                        null -> suggestion
                    }
                }
            }
            outfitRepository.saveSuggestion(finalSuggestion)
            _uiState.update {
                it.copy(
                    isSavingLook = false,
                    snackbarMessage = "Look guardado en Outfits",
                )
            }
        }
    }

    fun consumeSnackbar() = _uiState.update { it.copy(snackbarMessage = null) }

    companion object {
        fun factory(app: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val wda = app as WearingDrapeApp
                    return StylistViewModel(
                        garmentRepository = wda.garmentRepository,
                        outfitRepository = wda.outfitRepository,
                    ) as T
                }
            }
    }
}
