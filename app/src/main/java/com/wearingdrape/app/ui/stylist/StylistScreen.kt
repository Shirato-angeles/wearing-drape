package com.wearingdrape.app.ui.stylist

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.wearingdrape.app.R
import com.wearingdrape.app.data.Garment
import com.wearingdrape.app.data.GarmentGeneral
import com.wearingdrape.app.data.OutfitOccasion
import com.wearingdrape.app.data.QuickCapturePiece
import com.wearingdrape.app.data.SuggestedOutfit
import com.wearingdrape.app.ui.colorFromHex
import com.wearingdrape.app.ui.colorNameFromHex
import com.wearingdrape.app.ui.components.ColorSwatchPicker
import com.wearingdrape.app.ui.components.EditorialHeader
import com.wearingdrape.app.ui.components.GarmentPhotoBox

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StylistScreen(
    preselectedGarmentId: Long?,
    onPreselectionConsumed: () -> Unit,
    onAddGarmentClick: () -> Unit,
    viewModel: StylistViewModel = viewModel(
        factory = StylistViewModel.factory(
            LocalContext.current.applicationContext as Application,
        ),
    ),
) {
    val state by viewModel.uiState.collectAsState()
    val closet by viewModel.closetGarments.collectAsState()
    val ollamaConfig by viewModel.ollamaConfig.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(preselectedGarmentId) {
        if (preselectedGarmentId != null) {
            viewModel.preselectAnchorGarment(preselectedGarmentId)
            onPreselectionConsumed()
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.onQuickPhotoPicked(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val captured = pendingCameraUri
        if (success && captured != null) {
            viewModel.onQuickPhotoPicked(captured)
        }
        pendingCameraUri = null
    }

    state.swapSlotTarget?.let { targetSlot ->
        val candidates = closet.filter { it.generalKey == targetSlot.key }
        SwapGarmentBottomSheet(
            slot = targetSlot,
            candidates = candidates,
            photoResolver = viewModel::photoFile,
            onSelect = { garment -> viewModel.swapSlotWith(targetSlot, garment) },
            onDismiss = viewModel::dismissSwapSlot,
        )
    }

    if (state.ollamaSheet.visible) {
        OllamaSettingsBottomSheet(
            sheet = state.ollamaSheet,
            onEnabledChange = viewModel::onOllamaEnabledChange,
            onUrlChange = viewModel::onOllamaUrlChange,
            onModelChange = viewModel::onOllamaModelChange,
            onTestConnection = viewModel::testOllamaConnection,
            onSave = viewModel::saveOllamaSettings,
            onDismiss = viewModel::dismissOllamaSettings,
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            EditorialHeader(
                title = stringResource(R.string.stylist_title),
                subtitle = stringResource(R.string.stylist_subtitle),
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (ollamaConfig.enabled) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier.clickable(onClick = viewModel::openOllamaSettings),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = "Configurar Ollama",
                                modifier = Modifier.size(14.dp),
                                tint = if (ollamaConfig.enabled) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = if (ollamaConfig.enabled) {
                                    "Ollama"
                                } else {
                                    "Local"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ollamaConfig.enabled) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                },
            )

            // Selector de modo: Escoger ropa vs Desde foto
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.mode == StylistMode.CLOSET_PICK,
                    onClick = { viewModel.onModeChange(StylistMode.CLOSET_PICK) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    label = { Text(stringResource(R.string.stylist_mode_closet)) },
                )
                SegmentedButton(
                    selected = state.mode == StylistMode.QUICK_PHOTO,
                    onClick = { viewModel.onModeChange(StylistMode.QUICK_PHOTO) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    label = { Text(stringResource(R.string.stylist_mode_photo)) },
                )
            }

            // Ocasión o vibe
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.stylist_occasion_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(OutfitOccasion.entries) { occ ->
                        FilterChip(
                            selected = state.occasion == occ,
                            onClick = { viewModel.onOccasionSelected(occ) },
                            label = { Text(occ.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            // Bloque específico del modo
            if (state.mode == StylistMode.CLOSET_PICK) {
                ClosetPickerSection(
                    closet = closet,
                    selectedIds = state.selectedAnchorIds,
                    photoResolver = viewModel::photoFile,
                    onToggle = viewModel::onToggleAnchorGarment,
                    onClearAll = viewModel::onClearAnchors,
                    onAddGarmentClick = onAddGarmentClick,
                )
            } else {
                QuickPhotoSection(
                    state = state,
                    specifics = viewModel.specificsForQuickGeneral(state.quickGeneralKey),
                    fits = viewModel.fitsForQuickGeneral(state.quickGeneralKey),
                    colorOptions = viewModel.colorOptions,
                    onTakePhoto = {
                        val uri = viewModel.createCameraCaptureUri()
                        pendingCameraUri = uri
                        takePictureLauncher.launch(uri)
                    },
                    onPickGallery = {
                        pickMediaLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onAnalyzeWithOllama = viewModel::analyzeQuickPhotoWithOllama,
                    onGeneralChange = viewModel::onQuickGeneralChange,
                    onSpecificChange = viewModel::onQuickSpecificChange,
                    onColorChange = viewModel::onQuickColorChange,
                    onFitChange = viewModel::onQuickFitChange,
                    onSaveToggle = viewModel::onSaveQuickToClosetToggle,
                    onNameChange = viewModel::onQuickNameChange,
                )
            }

            // Prompt opcional de estilo
            OutlinedTextField(
                value = state.stylePrompt,
                onValueChange = viewModel::onStylePromptChange,
                label = { Text(stringResource(R.string.stylist_prompt_label)) },
                placeholder = { Text(stringResource(R.string.stylist_prompt_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )

            // CTA Generar
            Button(
                onClick = { viewModel.generateOutfit(incrementVariation = false) },
                enabled = !state.isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (state.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Combinando prendas…")
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_sparkles),
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (state.mode == StylistMode.QUICK_PHOTO) {
                            "Combinar esta prenda con mi armario"
                        } else {
                            stringResource(R.string.stylist_generate)
                        },
                    )
                }
            }

            // Resultado del Lookbook
            AnimatedVisibility(visible = state.suggestion != null && !state.isGenerating) {
                state.suggestion?.let { suggestion ->
                    OutfitResultCard(
                        suggestion = suggestion,
                        isSaving = state.isSavingLook,
                        photoResolver = viewModel::photoFile,
                        onSwapSlot = viewModel::openSwapSlot,
                        onRegenerate = { viewModel.generateOutfit(incrementVariation = true) },
                        onSaveLook = viewModel::saveCurrentOutfit,
                        onOpenOllamaSettings = viewModel::openOllamaSettings,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ClosetPickerSection(
    closet: List<Garment>,
    selectedIds: Set<Long>,
    photoResolver: (String?) -> java.io.File?,
    onToggle: (Garment) -> Unit,
    onClearAll: () -> Unit,
    onAddGarmentClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stylist_pick_anchor),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.stylist_pick_anchor_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selectedIds.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text("Quitar (${selectedIds.size})")
                }
            }
        }

        if (closet.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Tu armario aún está vacío. Agrega prendas primero.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onAddGarmentClick) {
                        Text("Agregar")
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(closet, key = { it.id }) { garment ->
                    val selected = garment.id in selectedIds
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .width(114.dp)
                            .clickable { onToggle(garment) },
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GarmentPhotoBox(
                                model = photoResolver(garment.photoPath),
                                contentDescription = garment.name,
                                colorHex = garment.color,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            Text(
                                text = garment.name,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = garment.specific,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickPhotoSection(
    state: StylistUiState,
    specifics: List<String>,
    fits: List<String>,
    colorOptions: List<String>,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onAnalyzeWithOllama: () -> Unit,
    onGeneralChange: (String) -> Unit,
    onSpecificChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onFitChange: (String) -> Unit,
    onSaveToggle: (Boolean) -> Unit,
    onNameChange: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.stylist_quick_photo_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (state.quickPhotoUri != null) {
                AsyncImage(
                    model = state.quickPhotoUri,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    text = stringResource(R.string.stylist_quick_photo_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onTakePhoto,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_camera),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.take_photo))
                }
                OutlinedButton(
                    onClick = onPickGallery,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_gallery),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.pick_photo))
                }
            }

            if (state.quickPhotoUri != null) {
                FilledTonalButton(
                    onClick = onAnalyzeWithOllama,
                    enabled = !state.isAnalyzingQuickPhoto,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (state.isAnalyzingQuickPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analizando foto con Ollama…")
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_sparkles),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detectar prenda y color con Ollama")
                    }
                }
            }

            state.quickError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Tipo general de la foto rápida
            Text(
                text = "¿Qué tipo de prenda es?",
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GarmentGeneral.entries.forEach { general ->
                    FilterChip(
                        selected = state.quickGeneralKey == general.key,
                        onClick = { onGeneralChange(general.key) },
                        label = { Text(general.displayLabel) },
                    )
                }
            }

            // Tipo específico
            if (specifics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    specifics.forEach { option ->
                        FilterChip(
                            selected = state.quickSpecific == option,
                            onClick = { onSpecificChange(option) },
                            label = { Text(option.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            // Color
            ColorSwatchPicker(
                options = colorOptions,
                selectedHex = state.quickColor,
                onSelect = onColorChange,
            )

            // Fit opcional
            if (fits.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fits.forEach { fit ->
                        val selected = state.quickFit == fit
                        FilterChip(
                            selected = selected,
                            onClick = { onFitChange(if (selected) "" else fit) },
                            label = { Text(fit) },
                        )
                    }
                }
            }

            // Toggle para guardar también en el closet
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.stylist_save_to_closet_toggle),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = state.saveQuickToCloset,
                    onCheckedChange = onSaveToggle,
                )
            }

            AnimatedVisibility(visible = state.saveQuickToCloset) {
                OutlinedTextField(
                    value = state.quickName,
                    onValueChange = onNameChange,
                    label = { Text("Nombre en tu armario") },
                    placeholder = { Text("Ej. Chaqueta vintage café") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }
    }
}

@Composable
private fun OutfitResultCard(
    suggestion: SuggestedOutfit,
    isSaving: Boolean,
    photoResolver: (String?) -> java.io.File?,
    onSwapSlot: (GarmentGeneral) -> Unit,
    onRegenerate: () -> Unit,
    onSaveLook: () -> Unit,
    onOpenOllamaSettings: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = suggestion.title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "${suggestion.occasion.label} · ${suggestion.engineLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = "${suggestion.harmonyScore}% armonía",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Grid 2x2 de las piezas del look
            val slots = listOf(
                GarmentGeneral.SUPERIOR to suggestion.superior,
                GarmentGeneral.INFERIOR to suggestion.inferior,
                GarmentGeneral.CALZADO to suggestion.calzado,
                GarmentGeneral.ACCESORIO to suggestion.accesorio,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                slots.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { (slot, garment) ->
                            val quickForSlot = suggestion.quickPiece?.takeIf { it.generalKey == slot.key }
                            OutfitSlotTile(
                                slot = slot,
                                garment = garment,
                                quickPiece = quickForSlot,
                                photoResolver = photoResolver,
                                onSwap = { onSwapSlot(slot) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Explicación y Tip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = suggestion.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Tip: ${suggestion.stylingTip}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            suggestion.missingPieceHint?.let { hint ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            suggestion.fallbackNotice?.let { notice ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onOpenOllamaSettings) {
                            Text("Configurar")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRegenerate,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.stylist_regenerate))
                }
                Button(
                    onClick = onSaveLook,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_heart),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.stylist_save_outfit))
                }
            }
        }
    }
}

@Composable
private fun OutfitSlotTile(
    slot: GarmentGeneral,
    garment: Garment?,
    quickPiece: QuickCapturePiece?,
    photoResolver: (String?) -> java.io.File?,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoModel: Any? = quickPiece?.photoUri ?: garment?.let { photoResolver(it.photoPath) }
    val titleText = when {
        quickPiece != null -> "${quickPiece.specific.replaceFirstChar { it.uppercase() }} (Foto)"
        garment != null -> garment.name
        else -> "Sin ${slot.displayLabel.lowercase()}"
    }
    val subText = when {
        quickPiece != null -> colorNameFromHex(quickPiece.color)
        garment != null -> "${garment.specific} · ${colorNameFromHex(garment.color)}"
        else -> "Toca para elegir"
    }
    val colorHex = quickPiece?.color ?: garment?.color

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onSwap),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                GarmentPhotoBox(
                    model = photoModel,
                    contentDescription = titleText,
                    colorHex = colorHex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = slot.displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = titleText,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_swap),
                    contentDescription = stringResource(R.string.stylist_swap_piece),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapGarmentBottomSheet(
    slot: GarmentGeneral,
    candidates: List<Garment>,
    photoResolver: (String?) -> java.io.File?,
    onSelect: (Garment) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Cambiar ${slot.displayLabel.lowercase()}",
                style = MaterialTheme.typography.titleLarge,
            )
            if (candidates.isEmpty()) {
                Text(
                    text = "Aún no tienes prendas en ${slot.displayLabel.lowercase()} dentro de tu armario.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(candidates, key = { it.id }) { garment ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(garment) },
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GarmentPhotoBox(
                                    model = photoResolver(garment.photoPath),
                                    contentDescription = garment.name,
                                    colorHex = garment.color,
                                    modifier = Modifier.size(56.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = garment.name,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(colorFromHex(garment.color))
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                        )
                                        Text(
                                            text = "${garment.specific} · ${colorNameFromHex(garment.color)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OllamaSettingsBottomSheet(
    sheet: OllamaSettingsSheetState,
    onEnabledChange: (Boolean) -> Unit,
    onUrlChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Conexión con Ollama",
                style = MaterialTheme.typography.headlineSmall,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Usar Ollama como estilista IA",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Si se apaga o falla la conexión, la app usa el motor local.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = sheet.enabled,
                    onCheckedChange = onEnabledChange,
                )
            }

            OutlinedTextField(
                value = sheet.baseUrl,
                onValueChange = onUrlChange,
                label = { Text("URL del servidor Ollama") },
                placeholder = { Text("http://10.0.2.2:11434") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = sheet.baseUrl.contains("10.0.2.2"),
                    onClick = { onUrlChange("http://10.0.2.2:11434") },
                    label = { Text("Emulador (10.0.2.2)") },
                )
                FilterChip(
                    selected = sheet.baseUrl.contains("192.168."),
                    onClick = { onUrlChange("http://192.168.1.10:11434") },
                    label = { Text("Red Wi-Fi (192.168.1.x)") },
                )
            }

            OutlinedTextField(
                value = sheet.modelName,
                onValueChange = onModelChange,
                label = { Text("Modelo de Ollama") },
                placeholder = { Text("llama3.2-vision, qwen2.5vl, gemma3, llava…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedButton(
                onClick = onTestConnection,
                enabled = !sheet.isTesting,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                if (sheet.isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Probando conexión…")
                } else {
                    Text("Probar conexión y listar modelos")
                }
            }

            sheet.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (sheet.isSuccess) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (sheet.isSuccess) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (sheet.availableModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Modelos detectados en tu Ollama",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        sheet.availableModels.forEach { model ->
                            FilterChip(
                                selected = sheet.modelName == model,
                                onClick = { onModelChange(model) },
                                label = { Text(model) },
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Tip: si pruebas desde un celular físico por Wi-Fi, inicia Ollama en tu PC con OLLAMA_HOST=0.0.0.0 y usa la IP local de tu PC (p. ej. http://192.168.1.50:11434). Para analizar fotos usa un modelo con visión como llama3.2-vision, qwen2.5vl, gemma3 o llava.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Guardar ajustes")
            }
        }
    }
}
