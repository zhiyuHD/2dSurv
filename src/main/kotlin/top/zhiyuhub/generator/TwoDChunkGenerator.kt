package top.zhiyuhub.generator

import org.bukkit.HeightMap
import org.bukkit.Material
import org.bukkit.generator.BiomeProvider
import org.bukkit.generator.ChunkGenerator
import org.bukkit.generator.WorldInfo
import java.util.Random
import java.util.logging.Logger
import kotlin.math.floor
import kotlin.math.roundToInt

class TwoDChunkGenerator(
    private val minX: Int = 0,
    private val maxX: Int = 1,
    private val surfaceMin: Int = 60,
    private val surfaceMax: Int = 72,
    private val enableOres: Boolean = true,
    private val log: Logger? = null
) : ChunkGenerator() {

    override fun generateNoise(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int, data: ChunkGenerator.ChunkData) {
        log?.info("[2DGen] generateNoise called for chunk [$chunkX, $chunkZ] - doing nothing")
    }

    override fun generateBedrock(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int, data: ChunkGenerator.ChunkData) {
        log?.info("[2DGen] generateBedrock called for chunk [$chunkX, $chunkZ] - doing nothing")
    }

    override fun generateSurface(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int, data: ChunkGenerator.ChunkData) {
        log?.info("[2DGen] generateSurface called for chunk [$chunkX, $chunkZ]")

        val seed = worldInfo.seed
        val minY = worldInfo.minHeight
        val maxY = worldInfo.maxHeight

        val worldChunkX = chunkX * 16
        val worldChunkZ = chunkZ * 16

        val surfaceLevels = HashMap<Int, HashMap<Int, Int>>()

        for (localX in 0..15) {
            val worldX = worldChunkX + localX
            if (worldX !in minX..maxX) continue

            for (localZ in 0..15) {
                val worldZ = worldChunkZ + localZ
                val surfaceY = getHeight(worldX, worldZ, seed)
                    .coerceIn(minY + 5, maxY - 5)

                surfaceLevels.getOrPut(localX) { HashMap() }[localZ] = surfaceY

                generateColumn(data, localX, localZ, surfaceY, minY, random)

                if (random.nextFloat() < 0.02f && surfaceY >= 60) {
                    placeTree(data, localX, localZ, surfaceY + 1, random)
                }
            }
        }

        generateCaves(data, chunkX, chunkZ, seed, minY, maxY, surfaceLevels)

        if (enableOres) {
            generateOres(data, chunkX, chunkZ, seed, minY, maxY, surfaceLevels)
        }

        generateVillageInChunk(data, chunkX, chunkZ, seed, surfaceLevels)
    }

    private fun generateCaves(
        data: ChunkGenerator.ChunkData,
        chunkX: Int, chunkZ: Int, seed: Long,
        minY: Int, maxY: Int,
        surfaceLevels: Map<Int, Map<Int, Int>>
    ) {
        val worldChunkX = chunkX * 16
        val worldChunkZ = chunkZ * 16

        for (localX in 0..15) {
            val worldX = worldChunkX + localX
            if (worldX !in minX..maxX) continue

            for (localZ in 0..15) {
                val worldZ = worldChunkZ + localZ
                val surfaceY = surfaceLevels[localX]?.get(localZ) ?: continue
                val caveFloor = (surfaceY - 3).coerceAtMost(40)

                val caveRegion = noise(worldX, worldZ, seed + 333, 40.0)
                if (caveRegion < 0.0) continue

                val caveMidY = (20 + noise(worldX, worldZ, seed + 444, 25.0) * 10).roundToInt()
                    .coerceIn(minY + 8, caveFloor - 6)
                val caveHalfHeight = (2 + (noise(worldX, worldZ, seed + 555, 15.0) * 0.5 + 0.5) * 4).roundToInt()
                    .coerceIn(2, 6)

                val cBottom = (caveMidY - caveHalfHeight).coerceAtLeast(minY + 3)
                val cTop = (caveMidY + caveHalfHeight).coerceAtMost(caveFloor - 1)

                if (cBottom > cTop) continue

                for (y in cBottom..cTop) {
                    val block = data.getType(localX, y, localZ)
                    if (block == Material.STONE) {
                        data.setBlock(localX, y, localZ, Material.CAVE_AIR)
                    }
                }
            }
        }
    }

    private fun placeTree(data: ChunkGenerator.ChunkData, localX: Int, localZ: Int, rootY: Int, random: Random) {
        val height = 4 + random.nextInt(3)
        val leafRadius = 2

        for (y in rootY until rootY + height) {
            data.setBlock(localX, y, localZ, Material.OAK_LOG)
        }

        val leafBase = rootY + height - 2
        for (dy in 0..2) {
            val radius = if (dy == 0) leafRadius - 1 else leafRadius
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (dx == 0 && dz == 0 && dy < 2) continue
                    if (dx * dx + dz * dz > radius * radius) continue
                    data.setBlock(localX + dx, leafBase + dy, localZ + dz, Material.OAK_LEAVES)
                }
            }
        }
    }

    override fun getBaseHeight(worldInfo: WorldInfo, random: Random, x: Int, z: Int, heightMap: HeightMap): Int {
        return getHeight(x, z, worldInfo.seed)
    }

    override fun getDefaultBiomeProvider(worldInfo: WorldInfo): BiomeProvider {
        return DefaultBiomeProvider()
    }

    private fun generateColumn(
        data: ChunkGenerator.ChunkData,
        localX: Int,
        localZ: Int,
        surfaceY: Int,
        minY: Int,
        random: Random
    ) {
        val seaLevel = 63

        for (y in minY..surfaceY) {
            when {
                y <= minY + 2 -> {
                    if (random.nextFloat() < 1.0f - (y - minY) * 0.3f) {
                        data.setBlock(localX, y, localZ, Material.BEDROCK)
                    }
                }
                y < surfaceY - 4 -> data.setBlock(localX, y, localZ, Material.STONE)
                y < surfaceY -> data.setBlock(localX, y, localZ, Material.DIRT)
                y == surfaceY -> data.setBlock(localX, y, localZ, Material.GRASS_BLOCK)
            }
        }

        if (surfaceY < seaLevel) {
            for (y in surfaceY + 1..seaLevel) {
                data.setBlock(localX, y, localZ, Material.WATER)
            }
        }
    }

    private fun generateOres(
        data: ChunkGenerator.ChunkData,
        chunkX: Int, chunkZ: Int, seed: Long,
        minY: Int, maxY: Int,
        surfaceLevels: Map<Int, Map<Int, Int>>
    ) {
        val worldChunkX = chunkX * 16
        val worldChunkZ = chunkZ * 16

        for (localX in 0..15) {
            val worldX = worldChunkX + localX
            if (worldX !in minX..maxX) continue

            for (localZ in 0..15) {
                val worldZ = worldChunkZ + localZ
                val surfaceY = surfaceLevels[localX]?.get(localZ) ?: continue

                val oreSeed = seed xor (worldX.toLong() shl 8) xor worldZ.toLong()
                val random = Random(oreSeed)

                for (y in minY + 5 until surfaceY - 4) {
                    if (data.getType(localX, y, localZ) != Material.STONE) continue

                    val n = caveNoise3D(worldX, y, worldZ, seed + 777, 8.0)
                    if (n > 0.3) continue

                    val oreType = when {
                        y < 16 && random.nextFloat() < 0.002f -> Material.DIAMOND_ORE
                        y < 32 && random.nextFloat() < 0.003f -> Material.GOLD_ORE
                        y < 16 && random.nextFloat() < 0.005f -> Material.REDSTONE_ORE
                        y < 64 && random.nextFloat() < 0.008f -> Material.IRON_ORE
                        random.nextFloat() < 0.015f -> Material.COAL_ORE
                        else -> null
                    }

                    if (oreType != null) {
                        data.setBlock(localX, y, localZ, oreType)
                    }
                }
            }
        }
    }

    companion object {
        private fun getHeight(x: Int, z: Int, seed: Long): Int {
            val base = 64.0
            val n1 = noise(x, z, seed, 50.0) * 12.0
            val n2 = noise(x, z, seed, 20.0) * 6.0
            val n3 = noise(x, z, seed + 1, 8.0) * 3.0
            return (base + n1 + n2 + n3).roundToInt().coerceIn(-64, 320)
        }

        private fun noise(x: Int, z: Int, seed: Long, scale: Double): Double {
            val sx = floor(x / scale).toInt()
            val sz = floor(z / scale).toInt()
            val fx = x / scale - sx
            val fz = z / scale - sz

            val v00 = hash(sx, sz, seed)
            val v10 = hash(sx + 1, sz, seed)
            val v01 = hash(sx, sz + 1, seed)
            val v11 = hash(sx + 1, sz + 1, seed)

            val ux = fx * fx * (3.0 - 2.0 * fx)
            val uz = fz * fz * (3.0 - 2.0 * fz)

            return v00 + (v10 - v00) * ux + (v01 - v00) * uz + (v11 - v10 - v01 + v00) * ux * uz
        }

        private fun hash(x: Int, z: Int, seed: Long): Double {
            var h = (seed + x * 374761393L + z * 668265263L).toInt()
            h = (h xor (h shr 13)) * 1274126177
            h = h xor (h shr 16)
            return (h.toDouble() / Int.MAX_VALUE)
        }

        private fun caveNoise3D(x: Int, y: Int, z: Int, seed: Long, scale: Double = 12.0): Double {
            val sx = floor(x / scale).toInt()
            val sy = floor(y / scale).toInt()
            val sz = floor(z / scale).toInt()
            val fx = x / scale - sx
            val fy = y / scale - sy
            val fz = z / scale - sz

            val ux = fx * fx * (3.0 - 2.0 * fx)
            val uy = fy * fy * (3.0 - 2.0 * fy)
            val uz = fz * fz * (3.0 - 2.0 * fz)

            val v000 = hash3(sx, sy, sz, seed)
            val v100 = hash3(sx + 1, sy, sz, seed)
            val v010 = hash3(sx, sy + 1, sz, seed)
            val v110 = hash3(sx + 1, sy + 1, sz, seed)
            val v001 = hash3(sx, sy, sz + 1, seed)
            val v101 = hash3(sx + 1, sy, sz + 1, seed)
            val v011 = hash3(sx, sy + 1, sz + 1, seed)
            val v111 = hash3(sx + 1, sy + 1, sz + 1, seed)

            fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t

            val c00 = lerp(v000, v100, ux)
            val c10 = lerp(v010, v110, ux)
            val c01 = lerp(v001, v101, ux)
            val c11 = lerp(v011, v111, ux)

            val c0 = lerp(c00, c10, uy)
            val c1 = lerp(c01, c11, uy)

            return lerp(c0, c1, uz)
        }

        private fun hash3(x: Int, y: Int, z: Int, seed: Long): Double {
            var h = (seed + x * 374761393L + y * 668265263L + z * 1274126177L).toInt()
            h = (h xor (h shr 13)) * 1274126177
            h = h xor (h shr 16)
            return (h.toDouble() / Int.MAX_VALUE)
        }
    }
}
