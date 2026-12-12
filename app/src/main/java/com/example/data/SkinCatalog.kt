package com.example.data

import androidx.compose.ui.graphics.Color

enum class BirdSilhouette {
    ROBIN,
    FALCON,
    FINCH,
    CROW,
    OWL,
    PHOENIX
}

data class BirdSkin(
    val id: String,
    val name: String,
    val tagline: String,
    val cost: Int,
    val silhouette: BirdSilhouette,
    val bodyColor: Color,
    val bellyColor: Color,
    val shadeColor: Color,
    val wingColor: Color,
    val beakColor: Color,
    val crestColor: Color,
    val visorColor: Color,
    val trailColors: List<Color>
)

object SkinCatalog {
    const val DEFAULT_SKIN_ID = "sky_robin"

    private val legacyIdMap: Map<String, String> = mapOf(
        "cyber_jay" to "sky_robin",
        "neon_phoenix" to "royal_phoenix",
        "bit_bot" to "brass_falcon",
        "plasma_duck" to "sunfire_finch",
        "void_raven" to "storm_crow",
        "golden_mech" to "frost_owl"
    )

    val skins: List<BirdSkin> = listOf(
        BirdSkin(
            id = "sky_robin",
            name = "SKY ROBIN",
            tagline = "Crimson citadel scout with brass goggles",
            cost = 0,
            silhouette = BirdSilhouette.ROBIN,
            bodyColor = Color(0xFFE0483E),
            bellyColor = Color(0xFFFFE5B8),
            shadeColor = Color(0xFF9E2722),
            wingColor = Color(0xFFF2A63B),
            beakColor = Color(0xFFFFD859),
            crestColor = Color(0xFFFF7A59),
            visorColor = Color(0xFFFFF8E6),
            trailColors = listOf(Color(0xFFFFD859), Color(0xFFE0483E))
        ),
        BirdSkin(
            id = "brass_falcon",
            name = "BRASS FALCON",
            tagline = "Clockwork glider forged in copper plate",
            cost = 60,
            silhouette = BirdSilhouette.FALCON,
            bodyColor = Color(0xFFD99B38),
            bellyColor = Color(0xFFF7E4B2),
            shadeColor = Color(0xFF8C5A1B),
            wingColor = Color(0xFF4AA8F0),
            beakColor = Color(0xFFF7F3E3),
            crestColor = Color(0xFFE05A47),
            visorColor = Color(0xFF8CE6FF),
            trailColors = listOf(Color(0xFFF2C14E), Color(0xFF4AA8F0))
        ),
        BirdSkin(
            id = "sunfire_finch",
            name = "SUNFIRE FINCH",
            tagline = "Canyon ember-runner with twin tail plumes",
            cost = 110,
            silhouette = BirdSilhouette.FINCH,
            bodyColor = Color(0xFFF27430),
            bellyColor = Color(0xFFFFF0BD),
            shadeColor = Color(0xFFA83918),
            wingColor = Color(0xFFFFD147),
            beakColor = Color(0xFFFFF3C4),
            crestColor = Color(0xFFE63946),
            visorColor = Color(0xFFFFFFFF),
            trailColors = listOf(Color(0xFFFFD147), Color(0xFFF27430), Color(0xFFE63946))
        ),
        BirdSkin(
            id = "storm_crow",
            name = "STORM CROW",
            tagline = "Foundry thunder-courier with arc feathers",
            cost = 180,
            silhouette = BirdSilhouette.CROW,
            bodyColor = Color(0xFF334459),
            bellyColor = Color(0xFF6B8199),
            shadeColor = Color(0xFF1A2430),
            wingColor = Color(0xFF56C2F0),
            beakColor = Color(0xFFE8B647),
            crestColor = Color(0xFF9CF2FF),
            visorColor = Color(0xFFFFE07D),
            trailColors = listOf(Color(0xFF56C2F0), Color(0xFFFFE07D))
        ),
        BirdSkin(
            id = "frost_owl",
            name = "FROST OWL",
            tagline = "Aurora sentinel with jade crystal brow",
            cost = 260,
            silhouette = BirdSilhouette.OWL,
            bodyColor = Color(0xFFE3F2F7),
            bellyColor = Color(0xFFFFFFFF),
            shadeColor = Color(0xFF89B0C4),
            wingColor = Color(0xFF3CCB7F),
            beakColor = Color(0xFFE8B647),
            crestColor = Color(0xFF6AE8D4),
            visorColor = Color(0xFF1B3A4B),
            trailColors = listOf(Color(0xFF6AE8D4), Color(0xFF3CCB7F), Color(0xFFE3F2F7))
        ),
        BirdSkin(
            id = "royal_phoenix",
            name = "ROYAL PHOENIX",
            tagline = "Legendary sovereign of all four skies",
            cost = 400,
            silhouette = BirdSilhouette.PHOENIX,
            bodyColor = Color(0xFFF5B72F),
            bellyColor = Color(0xFFFFF7D6),
            shadeColor = Color(0xFFB36814),
            wingColor = Color(0xFFE0483E),
            beakColor = Color(0xFFFFF0B8),
            crestColor = Color(0xFF3CCB7F),
            visorColor = Color(0xFFFFFFFF),
            trailColors = listOf(Color(0xFFFFE07D), Color(0xFFE0483E), Color(0xFF3CCB7F))
        )
    )

    fun normalizeId(id: String): String = legacyIdMap[id] ?: id

    fun byId(id: String): BirdSkin {
        val normalized = normalizeId(id)
        return skins.firstOrNull { it.id == normalized } ?: skins.first()
    }
}
