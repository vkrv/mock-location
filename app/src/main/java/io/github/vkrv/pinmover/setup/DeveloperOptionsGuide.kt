package io.github.vkrv.pinmover.setup

/**
 * Manufacturer-specific Build number paths. Unknown makers fall back to the
 * Pixel path, which matches stock Android.
 */
object DeveloperOptionsGuide {
    fun pathFor(manufacturer: String?): OemPath {
        val key = manufacturer.orEmpty().trim().lowercase()
        return when {
            key.contains("samsung") -> OemPath.Samsung
            key.contains("xiaomi") || key.contains("redmi") || key.contains("poco") -> OemPath.Xiaomi
            key.contains("huawei") || key.contains("honor") -> OemPath.Huawei
            key.contains("oneplus") -> OemPath.OnePlus
            key.contains("oppo") || key.contains("realme") -> OemPath.Oppo
            key.contains("vivo") -> OemPath.Vivo
            key.contains("google") || key.contains("pixel") -> OemPath.Pixel
            key.isBlank() -> OemPath.Pixel
            else -> OemPath.Generic
        }
    }
}

enum class OemPath {
    Pixel,
    Samsung,
    Xiaomi,
    Huawei,
    OnePlus,
    Oppo,
    Vivo,
    Generic,
}
