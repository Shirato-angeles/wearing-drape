package com.wearingdrape.app.data

/**
 * Catálogo estático versionado en código (spec 001, FR-013).
 *
 * Las prendas guardan strings snapshot ([GarmentEntity.specific] / `fit`),
 * no FKs al catálogo: agregar opciones aquí nunca modifica prendas guardadas.
 */
enum class GarmentGeneral(val key: String, val displayLabel: String) {
    SUPERIOR("SUPERIOR", "Superior"),
    INFERIOR("INFERIOR", "Inferior"),
    CALZADO("CALZADO", "Calzado"),
    ACCESORIO("ACCESORIO", "Accesorio");

    companion object {
        fun fromKey(key: String?): GarmentGeneral? =
            entries.firstOrNull { it.key == key }
    }
}

/** Tipos específicos por grupo (seed verbatim de spec.md Assumptions). */
val specificsByGeneral: Map<GarmentGeneral, List<String>> = mapOf(
    GarmentGeneral.SUPERIOR to listOf("camiseta", "camisa", "chaqueta", "sudadera", "jersey"),
    GarmentGeneral.INFERIOR to listOf("jean", "pantalón", "short", "falda"),
    GarmentGeneral.CALZADO to listOf("tenis", "botas", "zapatos", "sandalias"),
    GarmentGeneral.ACCESORIO to listOf("gorro", "gorra", "cinturón", "bufanda"),
)

/**
 * Fits sugeridos por grupo (seed verbatim de spec.md Assumptions).
 * CALZADO y ACCESORIO no tienen sugerencias: campo libre u oculto según UI,
 * nunca se sugieren fits de otro grupo (FR-005).
 */
val fitsByGeneral: Map<GarmentGeneral, List<String>> = mapOf(
    GarmentGeneral.SUPERIOR to listOf("oversize", "boxy", "regular", "slim"),
    GarmentGeneral.INFERIOR to listOf("loose fit", "baggy fit", "slim", "recto", "skinny"),
    GarmentGeneral.CALZADO to emptyList(),
    GarmentGeneral.ACCESORIO to emptyList(),
)

/**
 * Paleta predefinida del picker de color (spec 001 FR-011).
 * Solo hexadecimales "#RRGGBB", sin nombres ni texto libre: la prenda
 * guarda el hex elegido.
 */
val colorOptions: List<String> = listOf(
    "#000000",
    "#FFFFFF",
    "#9E9E9E",
    "#1E3A8A",
    "#29B6F6",
    "#D32F2F",
    "#2E7D32",
    "#F5F5DC",
    "#795548",
    "#F48FB1",
    "#FFEB3B",
    "#7B1FA2",
)

/** Etiquetas amigables en UI para cada hex de la paleta (no se persisten). */
val colorLabelByHex: Map<String, String> = mapOf(
    "#000000" to "Negro",
    "#FFFFFF" to "Blanco",
    "#9E9E9E" to "Gris",
    "#1E3A8A" to "Azul marino",
    "#29B6F6" to "Azul cielo",
    "#D32F2F" to "Rojo",
    "#2E7D32" to "Verde",
    "#F5F5DC" to "Beige",
    "#795548" to "Café",
    "#F48FB1" to "Rosa",
    "#FFEB3B" to "Amarillo",
    "#7B1FA2" to "Morado",
)

/** Ocasiones / estilos disponibles en Estudio IA. */
enum class OutfitOccasion(
    val key: String,
    val label: String,
    val tagline: String,
) {
    CASUAL("CASUAL", "Casual", "Relajado para el día a día"),
    STREETWEAR("STREETWEAR", "Urbano", "Siluetas amplias y actitud"),
    WORK("WORK", "Trabajo", "Pulido, limpio y versátil"),
    DATE_NIGHT("DATE_NIGHT", "Cita / Noche", "Contraste y presencia"),
    SPORT("SPORT", "Deportivo", "Cómodo y en movimiento"),
    LAYERED("LAYERED", "Frío / Capas", "Abrigo con balance"),
    ;

    companion object {
        fun fromKey(key: String?): OutfitOccasion =
            entries.firstOrNull { it.key == key } ?: CASUAL
    }
}
