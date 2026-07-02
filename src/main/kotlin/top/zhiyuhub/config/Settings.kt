package top.zhiyuhub.config

import org.bukkit.configuration.file.FileConfiguration

class Settings(config: FileConfiguration) {
    val worldName: String = config.getString("world.name", "world")!!
    val replaceOnStartup: Boolean = config.getBoolean("world.replace-on-startup", true)
    val minX: Int = config.getInt("bounds.min-x", 0)
    val maxX: Int = config.getInt("bounds.max-x", 1)
    val surfaceHeightMin: Int = config.getInt("generation.surface-height-min", 60)
    val surfaceHeightMax: Int = config.getInt("generation.surface-height-max", 72)
    val enableOres: Boolean = config.getBoolean("generation.enable-ores", true)

    fun isInBounds(x: Int): Boolean = x in minX..maxX
    fun isInBounds(x: Double): Boolean = x >= minX.toDouble() && x < (maxX + 1).toDouble()
    fun clampX(x: Double): Double = x.coerceIn(minX.toDouble(), (maxX + 1).toDouble() - 0.001)
    fun clampX(x: Int): Int = x.coerceIn(minX, maxX)
}
