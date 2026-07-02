package top.zhiyuhub.generator

import org.bukkit.block.Biome
import org.bukkit.generator.BiomeProvider
import org.bukkit.generator.WorldInfo

class DefaultBiomeProvider : BiomeProvider() {
    override fun getBiome(worldInfo: WorldInfo, x: Int, y: Int, z: Int): Biome {
        return Biome.PLAINS
    }

    override fun getBiomes(worldInfo: WorldInfo): List<Biome> {
        return listOf(Biome.PLAINS)
    }
}
