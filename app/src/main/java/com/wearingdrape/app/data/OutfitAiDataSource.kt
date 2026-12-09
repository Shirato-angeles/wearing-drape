package com.wearingdrape.app.data

import android.net.Uri
import kotlin.math.abs

/** Pieza rápida capturada/elegida con foto en Estudio IA antes de guardarse en closet. */
data class QuickCapturePiece(
    val generalKey: String,
    val specific: String,
    val color: String,
    val fit: String?,
    val photoUri: Uri,
)

/** Parámetros de entrada para el motor de recomendación de outfits (local o LLM). */
data class OutfitGenerationRequest(
    val occasion: OutfitOccasion,
    val anchorGarmentIds: Set<Long> = emptySet(),
    val quickPiece: QuickCapturePiece? = null,
    val stylePrompt: String = "",
    val variationSeed: Int = 0,
)

/** Resultado generado por [OutfitAiDataSource]. */
data class SuggestedOutfit(
    val title: String,
    val occasion: OutfitOccasion,
    val superior: Garment?,
    val inferior: Garment?,
    val calzado: Garment?,
    val accesorio: Garment?,
    val quickPiece: QuickCapturePiece? = null,
    val harmonyScore: Int,
    val explanation: String,
    val stylingTip: String,
    val missingPieceHint: String? = null,
    val engineLabel: String = "Motor de estilo local",
)

/**
 * Contrato de fuente de datos IA para recomendación de outfits (Constitución II).
 * Permite conectar Gemini / backend LLM sin tocar UI ni ViewModels.
 */
interface OutfitAiDataSource {
    suspend fun suggestOutfit(
        request: OutfitGenerationRequest,
        closet: List<Garment>,
    ): SuggestedOutfit
}

/**
 * Motor local inteligente de estilismo (sin necesidad de API key aún).
 *
 * Evalúa armonía cromática (neutros, monocromía, complementarios y contraste),
 * coherencia de ocasión/silueta y palabras clave del prompt del usuario para
 * armar combinaciones realistas con lo que hay en el closet.
 */
class LocalStylistEngine : OutfitAiDataSource {

    private val neutralHexes = setOf(
        "#000000", "#FFFFFF", "#9E9E9E", "#F5F5DC", "#795548", "#1E3A8A",
    )

    override suspend fun suggestOutfit(
        request: OutfitGenerationRequest,
        closet: List<Garment>,
    ): SuggestedOutfit {
        val anchors = closet.filter { it.id in request.anchorGarmentIds }
        val anchorBySlot = mutableMapOf<GarmentGeneral, Garment>()
        anchors.forEach { garment ->
            val general = GarmentGeneral.fromKey(garment.generalKey) ?: return@forEach
            if (!anchorBySlot.containsKey(general)) {
                anchorBySlot[general] = garment
            }
        }

        val quickSlot = request.quickPiece?.let { GarmentGeneral.fromKey(it.generalKey) }
        val promptTokens = request.stylePrompt
            .lowercase()
            .split(" ", ",", ".", ";")
            .map { it.trim() }
            .filter { it.length >= 3 }

        val superiors = closet.filter { it.generalKey == GarmentGeneral.SUPERIOR.key }
        val inferiors = closet.filter { it.generalKey == GarmentGeneral.INFERIOR.key }
        val footwear = closet.filter { it.generalKey == GarmentGeneral.CALZADO.key }
        val accessories = closet.filter { it.generalKey == GarmentGeneral.ACCESORIO.key }

        val chosenSuperior = when {
            quickSlot == GarmentGeneral.SUPERIOR -> null
            anchorBySlot.containsKey(GarmentGeneral.SUPERIOR) -> anchorBySlot[GarmentGeneral.SUPERIOR]
            else -> pickBestCandidate(
                candidates = superiors,
                referenceColors = collectColors(anchorBySlot.values, request.quickPiece),
                occasion = request.occasion,
                promptTokens = promptTokens,
                seed = request.variationSeed,
            )
        }

        val refColorsAfterSup = collectColors(
            listOfNotNull(chosenSuperior) + anchorBySlot.values,
            request.quickPiece,
        )

        val chosenInferior = when {
            quickSlot == GarmentGeneral.INFERIOR -> null
            anchorBySlot.containsKey(GarmentGeneral.INFERIOR) -> anchorBySlot[GarmentGeneral.INFERIOR]
            else -> pickBestCandidate(
                candidates = inferiors,
                referenceColors = refColorsAfterSup,
                occasion = request.occasion,
                promptTokens = promptTokens,
                seed = request.variationSeed + 1,
            )
        }

        val refColorsAfterInf = collectColors(
            listOfNotNull(chosenSuperior, chosenInferior) + anchorBySlot.values,
            request.quickPiece,
        )

        val chosenCalzado = when {
            quickSlot == GarmentGeneral.CALZADO -> null
            anchorBySlot.containsKey(GarmentGeneral.CALZADO) -> anchorBySlot[GarmentGeneral.CALZADO]
            else -> pickBestCandidate(
                candidates = footwear,
                referenceColors = refColorsAfterInf,
                occasion = request.occasion,
                promptTokens = promptTokens,
                seed = request.variationSeed + 2,
            )
        }

        val refColorsAfterFoot = collectColors(
            listOfNotNull(chosenSuperior, chosenInferior, chosenCalzado) + anchorBySlot.values,
            request.quickPiece,
        )

        val chosenAccesorio = when {
            quickSlot == GarmentGeneral.ACCESORIO -> null
            anchorBySlot.containsKey(GarmentGeneral.ACCESORIO) -> anchorBySlot[GarmentGeneral.ACCESORIO]
            accessories.isEmpty() -> null
            else -> pickBestCandidate(
                candidates = accessories,
                referenceColors = refColorsAfterFoot,
                occasion = request.occasion,
                promptTokens = promptTokens,
                seed = request.variationSeed + 3,
            )
        }

        val allColors = buildList {
            chosenSuperior?.color?.let(::add)
            chosenInferior?.color?.let(::add)
            chosenCalzado?.color?.let(::add)
            chosenAccesorio?.color?.let(::add)
            request.quickPiece?.color?.let(::add)
        }

        val harmony = computeHarmonyScore(allColors)
        val missingHint = buildMissingHint(
            hasSuperior = chosenSuperior != null || quickSlot == GarmentGeneral.SUPERIOR,
            hasInferior = chosenInferior != null || quickSlot == GarmentGeneral.INFERIOR,
            hasCalzado = chosenCalzado != null || quickSlot == GarmentGeneral.CALZADO,
        )

        val title = buildOutfitTitle(
            occasion = request.occasion,
            colors = allColors,
            variationSeed = request.variationSeed,
        )

        val explanation = buildExplanation(
            occasion = request.occasion,
            superior = chosenSuperior,
            inferior = chosenInferior,
            calzado = chosenCalzado,
            accesorio = chosenAccesorio,
            quickPiece = request.quickPiece,
            harmonyScore = harmony,
            stylePrompt = request.stylePrompt,
        )

        val stylingTip = buildStylingTip(
            occasion = request.occasion,
            superior = chosenSuperior,
            inferior = chosenInferior,
            quickPiece = request.quickPiece,
            variationSeed = request.variationSeed,
        )

        return SuggestedOutfit(
            title = title,
            occasion = request.occasion,
            superior = chosenSuperior,
            inferior = chosenInferior,
            calzado = chosenCalzado,
            accesorio = chosenAccesorio,
            quickPiece = request.quickPiece,
            harmonyScore = harmony,
            explanation = explanation,
            stylingTip = stylingTip,
            missingPieceHint = missingHint,
            engineLabel = "Estilista IA local · Listo para Gemini",
        )
    }

    private fun collectColors(
        garments: Collection<Garment>,
        quickPiece: QuickCapturePiece?,
    ): List<String> = buildList {
        garments.forEach { add(it.color) }
        quickPiece?.color?.let { add(it) }
    }

    private fun pickBestCandidate(
        candidates: List<Garment>,
        referenceColors: List<String>,
        occasion: OutfitOccasion,
        promptTokens: List<String>,
        seed: Int,
    ): Garment? {
        if (candidates.isEmpty()) return null
        val scored = candidates.map { garment ->
            var score = 50
            score += occasionScore(garment, occasion)
            score += promptMatchScore(garment, promptTokens)
            score += colorPairScore(garment.color, referenceColors)
            garment to score
        }.sortedByDescending { it.second }

        val topPoolSize = minOf(3, scored.size)
        val index = if (topPoolSize <= 1) 0 else abs(seed) % topPoolSize
        return scored[index].first
    }

    private fun occasionScore(garment: Garment, occasion: OutfitOccasion): Int {
        val spec = garment.specific.lowercase()
        val fit = garment.fit?.lowercase().orEmpty()
        return when (occasion) {
            OutfitOccasion.CASUAL -> when {
                spec in setOf("camiseta", "sudadera", "jean", "tenis", "gorra") -> 22
                fit in setOf("regular", "oversize", "loose fit", "recto") -> 12
                else -> 6
            }
            OutfitOccasion.STREETWEAR -> when {
                fit in setOf("oversize", "boxy", "baggy fit", "loose fit") -> 28
                spec in setOf("sudadera", "chaqueta", "camiseta", "tenis", "gorro", "gorra") -> 18
                else -> 4
            }
            OutfitOccasion.WORK -> when {
                spec in setOf("camisa", "chaqueta", "jersey", "pantalón", "zapatos", "botas", "cinturón") -> 26
                fit in setOf("regular", "slim", "recto") -> 14
                else -> 2
            }
            OutfitOccasion.DATE_NIGHT -> when {
                spec in setOf("camisa", "chaqueta", "pantalón", "falda", "botas", "zapatos") -> 24
                garment.color in setOf("#000000", "#FFFFFF", "#1E3A8A", "#795548", "#D32F2F") -> 14
                else -> 6
            }
            OutfitOccasion.SPORT -> when {
                spec in setOf("camiseta", "sudadera", "short", "tenis", "gorra") -> 28
                fit in setOf("loose fit", "regular", "oversize") -> 10
                else -> 0
            }
            OutfitOccasion.LAYERED -> when {
                spec in setOf("chaqueta", "sudadera", "jersey", "jean", "pantalón", "botas", "bufanda", "gorro") -> 26
                else -> 4
            }
        }
    }

    private fun promptMatchScore(garment: Garment, tokens: List<String>): Int {
        if (tokens.isEmpty()) return 0
        val colorName = colorLabelByHex[garment.color]?.lowercase().orEmpty()
        val haystack = listOf(
            garment.name,
            garment.specific,
            garment.fit.orEmpty(),
            garment.notes,
            colorName,
        ).joinToString(" ").lowercase()
        return tokens.sumOf { token -> if (haystack.contains(token)) 20 else 0 }
    }

    private fun colorPairScore(candidateHex: String, refColors: List<String>): Int {
        if (refColors.isEmpty()) return if (candidateHex in neutralHexes) 14 else 10
        var total = 0
        refColors.forEach { ref ->
            total += when {
                candidateHex == ref -> 12 // monocromático
                candidateHex in neutralHexes || ref in neutralHexes -> 18
                else -> {
                    val dist = colorDistance(candidateHex, ref)
                    if (dist > 140) 10 else 4
                }
            }
        }
        return total / refColors.size
    }

    private fun computeHarmonyScore(colors: List<String>): Int {
        if (colors.size <= 1) return 86
        var score = 78
        val nonNeutrals = colors.filter { it !in neutralHexes }.distinct()
        val neutrals = colors.filter { it in neutralHexes }
        if (neutrals.isNotEmpty()) score += 10
        if (nonNeutrals.size <= 1) score += 9
        else if (nonNeutrals.size == 2) score += 3
        else score -= 8
        if (colors.distinct().size < colors.size) score += 4
        return score.coerceIn(68, 98)
    }

    private fun colorDistance(hexA: String, hexB: String): Int {
        val (r1, g1, b1) = parseRgb(hexA)
        val (r2, g2, b2) = parseRgb(hexB)
        return abs(r1 - r2) + abs(g1 - g2) + abs(b1 - b2)
    }

    private fun parseRgb(hex: String): Triple<Int, Int, Int> {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return Triple(128, 128, 128)
        return runCatching {
            Triple(
                clean.substring(0, 2).toInt(16),
                clean.substring(2, 4).toInt(16),
                clean.substring(4, 6).toInt(16),
            )
        }.getOrDefault(Triple(128, 128, 128))
    }

    private fun buildMissingHint(
        hasSuperior: Boolean,
        hasInferior: Boolean,
        hasCalzado: Boolean,
    ): String? {
        val missing = buildList {
            if (!hasSuperior) add("prenda superior")
            if (!hasInferior) add("prenda inferior")
            if (!hasCalzado) add("calzado")
        }
        if (missing.isEmpty()) return null
        return "Aún te falta ${missing.joinToString(" y ")} en tu armario para completar el look 100%."
    }

    private fun buildOutfitTitle(
        occasion: OutfitOccasion,
        colors: List<String>,
        variationSeed: Int,
    ): String {
        val mainColorName = colors.firstOrNull()?.let { colorLabelByHex[it] } ?: "Esencial"
        val prefixes = when (occasion) {
            OutfitOccasion.CASUAL -> listOf("Esencial", "Relax", "Cotidiano")
            OutfitOccasion.STREETWEAR -> listOf("Urbano", "Volumen", "Street")
            OutfitOccasion.WORK -> listOf("Smart", "Editorial", "Pulido")
            OutfitOccasion.DATE_NIGHT -> listOf("Nocturno", "Acento", "Clean")
            OutfitOccasion.SPORT -> listOf("Activo", "Dinámico", "Ligero")
            OutfitOccasion.LAYERED -> listOf("Capas", "Texturas", "Otoñal")
        }
        val prefix = prefixes[abs(variationSeed) % prefixes.size]
        return "$prefix en $mainColorName"
    }

    private fun buildExplanation(
        occasion: OutfitOccasion,
        superior: Garment?,
        inferior: Garment?,
        calzado: Garment?,
        accesorio: Garment?,
        quickPiece: QuickCapturePiece?,
        harmonyScore: Int,
        stylePrompt: String,
    ): String {
        val parts = buildList {
            quickPiece?.let {
                val c = colorLabelByHex[it.color]?.lowercase() ?: it.color
                add("la pieza capturada (${it.specific} $c)")
            }
            superior?.let {
                val c = colorLabelByHex[it.color]?.lowercase() ?: it.color
                add("${it.specific} $c")
            }
            inferior?.let {
                val c = colorLabelByHex[it.color]?.lowercase() ?: it.color
                add("${it.specific} $c")
            }
            calzado?.let {
                val c = colorLabelByHex[it.color]?.lowercase() ?: it.color
                add("${it.specific} $c")
            }
            accesorio?.let { add(it.specific) }
        }
        val base = if (parts.isEmpty()) {
            "Agrega prendas a tu armario para recibir combinaciones personalizadas."
        } else {
            "Combina ${parts.joinToString(" + ")} para un balance ${occasion.label.lowercase()} con $harmonyScore% de armonía cromática."
        }
        return if (stylePrompt.isNotBlank()) {
            "$base Adaptado a tu búsqueda: \"${stylePrompt.trim()}\"."
        } else {
            base
        }
    }

    private fun buildStylingTip(
        occasion: OutfitOccasion,
        superior: Garment?,
        inferior: Garment?,
        quickPiece: QuickCapturePiece?,
        variationSeed: Int,
    ): String {
        val supFit = superior?.fit ?: if (quickPiece?.generalKey == GarmentGeneral.SUPERIOR.key) quickPiece.fit else null
        val infFit = inferior?.fit ?: if (quickPiece?.generalKey == GarmentGeneral.INFERIOR.key) quickPiece.fit else null

        return when {
            supFit == "oversize" || supFit == "boxy" ->
                "Juega con las proporciones: deja caer la parte superior suelta y equilibra con el calzado limpio."
            infFit == "baggy fit" || infFit == "loose fit" ->
                "Un doblez sutil en el bajo del pantalón estiliza la silueta y destaca tus tenis o botas."
            occasion == OutfitOccasion.WORK ->
                "Fajar parcialmente la prenda superior ordena la cintura y eleva el conjunto al instante."
            occasion == OutfitOccasion.LAYERED ->
                "Lleva la capa exterior abierta para mostrar contraste vertical y alargar la figura."
            abs(variationSeed) % 2 == 0 ->
                "Mantén los accesorios en tonos neutros o metálicos discretos para no competir con el color principal."
            else ->
                "Doblar ligeramente las mangas aporta un aire relajado e intencional al conjunto."
        }
    }
}
