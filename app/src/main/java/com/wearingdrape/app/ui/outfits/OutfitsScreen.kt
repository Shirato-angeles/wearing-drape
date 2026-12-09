package com.wearingdrape.app.ui.outfits

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wearingdrape.app.R
import com.wearingdrape.app.data.GarmentGeneral
import com.wearingdrape.app.data.SavedOutfit
import com.wearingdrape.app.ui.colorNameFromHex
import com.wearingdrape.app.ui.components.EditorialHeader
import com.wearingdrape.app.ui.components.EmptyStatePanel
import com.wearingdrape.app.ui.components.GarmentPhotoBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutfitsScreen(
    onGoToStylist: () -> Unit,
    viewModel: OutfitsViewModel = viewModel(
        factory = OutfitsViewModel.factory(
            LocalContext.current.applicationContext as Application,
        ),
    ),
) {
    val outfits by viewModel.outfits.collectAsState()
    val onlyFavorites by viewModel.onlyFavorites.collectAsState()
    val totalCount by viewModel.totalCount.collectAsState()
    val selectedOutfit by viewModel.selectedOutfit.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMsg = stringResource(R.string.outfit_deleted)
    var deletedPending by remember { mutableStateOf(false) }

    LaunchedEffect(deletedPending) {
        if (deletedPending) {
            snackbarHostState.showSnackbar(deletedMsg)
            deletedPending = false
        }
    }

    selectedOutfit?.let { outfit ->
        OutfitDetailSheet(
            outfit = outfit,
            photoResolver = viewModel::photoFile,
            onToggleFavorite = { viewModel.toggleFavorite(outfit) },
            onDelete = { viewModel.deleteOutfit(outfit.id) { deletedPending = true } },
            onDismiss = viewModel::dismissDetail,
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EditorialHeader(
                    title = stringResource(R.string.outfits_title),
                    subtitle = stringResource(R.string.outfits_subtitle),
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "$totalCount looks",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    },
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !onlyFavorites,
                        onClick = { viewModel.setOnlyFavorites(false) },
                        label = { Text("Todos") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    FilterChip(
                        selected = onlyFavorites,
                        onClick = { viewModel.setOnlyFavorites(true) },
                        label = { Text("Favoritos") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }

            if (outfits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    EmptyStatePanel(
                        iconRes = R.drawable.ic_lookbook,
                        title = if (onlyFavorites && totalCount > 0) {
                            "No tienes looks favoritos todavía"
                        } else {
                            stringResource(R.string.outfits_empty)
                        },
                        hint = if (onlyFavorites && totalCount > 0) {
                            "Marca el corazón en cualquier outfit guardado para encontrarlo aquí rápido."
                        } else {
                            stringResource(R.string.outfits_empty_hint)
                        },
                        actionLabel = if (totalCount == 0) "Ir a Estudio IA" else null,
                        onAction = if (totalCount == 0) onGoToStylist else null,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 4.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(outfits, key = { it.id }) { outfit ->
                        SavedOutfitCard(
                            outfit = outfit,
                            photoResolver = viewModel::photoFile,
                            onClick = { viewModel.selectOutfit(outfit) },
                            onToggleFavorite = { viewModel.toggleFavorite(outfit) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedOutfitCard(
    outfit: SavedOutfit,
    photoResolver: (String?) -> java.io.File?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = outfit.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${outfit.occasion.label} · ${outfit.harmonyScore}% armonía",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        painter = painterResource(R.drawable.ic_heart),
                        contentDescription = "Favorito",
                        tint = if (outfit.isFavorite) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Tira de piezas del outfit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val thumbs = listOf(
                    GarmentGeneral.SUPERIOR to outfit.superior,
                    GarmentGeneral.INFERIOR to outfit.inferior,
                    GarmentGeneral.CALZADO to outfit.calzado,
                    GarmentGeneral.ACCESORIO to outfit.accesorio,
                )
                thumbs.forEach { (slot, garment) ->
                    val isQuickSlot = outfit.quickGeneralKey == slot.key && outfit.quickPhotoPath != null
                    val model = when {
                        isQuickSlot -> photoResolver(outfit.quickPhotoPath)
                        garment != null -> photoResolver(garment.photoPath)
                        else -> null
                    }
                    val color = if (isQuickSlot) outfit.quickColor else garment?.color
                    GarmentPhotoBox(
                        model = model,
                        contentDescription = garment?.name ?: slot.displayLabel,
                        colorHex = color,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.95f),
                    )
                }
            }

            Text(
                text = outfit.aiExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OutfitDetailSheet(
    outfit: SavedOutfit,
    photoResolver: (String?) -> java.io.File?,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = outfit.title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "${outfit.occasion.label} · ${outfit.harmonyScore}% armonía",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        painter = painterResource(R.drawable.ic_heart),
                        contentDescription = "Favorito",
                        tint = if (outfit.isFavorite) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                    )
                }
            }

            val slots = listOf(
                GarmentGeneral.SUPERIOR to outfit.superior,
                GarmentGeneral.INFERIOR to outfit.inferior,
                GarmentGeneral.CALZADO to outfit.calzado,
                GarmentGeneral.ACCESORIO to outfit.accesorio,
            )
            slots.forEach { (slot, garment) ->
                val isQuickSlot = outfit.quickGeneralKey == slot.key && outfit.quickPhotoPath != null
                if (garment != null || isQuickSlot) {
                    val photo = if (isQuickSlot) photoResolver(outfit.quickPhotoPath) else photoResolver(garment?.photoPath)
                    val title = if (isQuickSlot) {
                        "${outfit.quickSpecific ?: slot.displayLabel} (Foto rápida)"
                    } else {
                        garment?.name.orEmpty()
                    }
                    val color = if (isQuickSlot) outfit.quickColor else garment?.color
                    val desc = if (isQuickSlot) {
                        color?.let { colorNameFromHex(it) }.orEmpty()
                    } else {
                        "${garment?.specific} · ${garment?.color?.let { colorNameFromHex(it) }}"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GarmentPhotoBox(
                                model = photo,
                                contentDescription = title,
                                colorHex = color,
                                modifier = Modifier.size(54.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slot.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = outfit.aiExplanation, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Tip: ${outfit.aiStylingTip}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Eliminar outfit")
            }
        }
    }
}
