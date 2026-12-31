package io.github.vkrv.pinmover.ui.map

import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory

/**
 * OpenFreeMap `dark` keeps roads and water almost as dark as the land, so
 * streets disappear. These paint overrides stay on the dark style URL from
 * DESIGN.md and raise contrast for water, roads, buildings, and labels.
 */
object DarkMapStyle {
    const val BACKGROUND = "#1B2428"
    const val WATER = "#1E4F68"
    const val WATERWAY = "#2A6A86"
    const val ROAD_MINOR = "#6A7C82"
    const val ROAD_MAJOR_INNER = "#8FA0A6"
    const val ROAD_MAJOR_CASING = "#C5CED1"
    const val ROAD_PATH = "#5C6E74"
    const val MOTORWAY_INNER = "#D4EBE9"
    const val BUILDING = "#2C3A40"
    const val PARK = "#243832"
    const val LABEL = "#E7E2D8"
    const val LABEL_HALO = "#1B2428"
    const val BOUNDARY = "#8A969A"

    fun apply(style: Style) {
        setBackground(style, "background", BACKGROUND)
        setFill(style, "water", WATER)
        setLine(style, "waterway", WATERWAY)
        setFill(style, "landcover_wood", PARK)
        setFill(style, "landuse_park", PARK)
        setFill(style, "landuse_residential", "#243036")
        setFill(style, "building", BUILDING)
        setLine(style, "highway_path", ROAD_PATH)
        setLine(style, "highway_minor", ROAD_MINOR)
        setLine(style, "highway_major_subtle", ROAD_MAJOR_INNER)
        setLine(style, "highway_major_casing", ROAD_MAJOR_CASING)
        setLine(style, "highway_major_inner", ROAD_MAJOR_INNER)
        setLine(style, "highway_motorway_casing", ROAD_MAJOR_CASING)
        setLine(style, "highway_motorway_inner", MOTORWAY_INNER)
        setLine(style, "highway_motorway_subtle", ROAD_MAJOR_INNER)
        setLine(style, "boundary_state", BOUNDARY)
        setLine(style, "boundary_country_z0-4", BOUNDARY)
        setLine(style, "boundary_country_z5-", BOUNDARY)
        listOf(
            "water_name",
            "highway_name_other",
            "highway_name_motorway",
            "place_other",
            "place_suburb",
            "place_village",
            "place_town",
            "place_city",
            "place_city_large",
            "place_state",
            "place_country_other",
            "place_country_minor",
            "place_country_major",
        ).forEach { id ->
            setLabel(style, id)
        }
    }

    private fun setBackground(style: Style, id: String, color: String) {
        style.getLayer(id)?.setProperties(PropertyFactory.backgroundColor(color))
    }

    private fun setFill(style: Style, id: String, color: String) {
        style.getLayer(id)?.setProperties(PropertyFactory.fillColor(color))
    }

    private fun setLine(style: Style, id: String, color: String) {
        style.getLayer(id)?.setProperties(PropertyFactory.lineColor(color))
    }

    private fun setLabel(style: Style, id: String) {
        style.getLayer(id)?.setProperties(
            PropertyFactory.textColor(LABEL),
            PropertyFactory.textHaloColor(LABEL_HALO),
            PropertyFactory.textHaloWidth(1.2f),
        )
    }
}
