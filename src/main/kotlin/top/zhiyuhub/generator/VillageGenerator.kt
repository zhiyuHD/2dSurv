package top.zhiyuhub.generator

import org.bukkit.Material
import org.bukkit.block.BlockFace
import org.bukkit.block.data.Bisected
import org.bukkit.block.data.type.Bed
import org.bukkit.block.data.type.Door
import org.bukkit.block.data.type.Slab
import org.bukkit.block.data.type.Stairs
import org.bukkit.generator.ChunkGenerator

private class BuildingDef(
    val halfLen: Int,
    val wallMat: Material,
    val roofMat: Material,
    val wallHeight: Int = 3,
    val hasPeaked: Boolean = false,
    val workstations: List<Workstation> = emptyList(),
    val symmetricalFarm: Boolean = false,
    val bedOffZ: Int? = null
)

private data class Workstation(val zOffset: Int, val mat: Material)

private val HOUSE = BuildingDef(
    halfLen = 4, wallMat = Material.OAK_LOG, roofMat = Material.OAK_SLAB,
    hasPeaked = true,
    workstations = listOf(
        Workstation(-2, Material.LECTERN),
        Workstation(0, Material.BARREL),
        Workstation(2, Material.FLETCHING_TABLE)
    ),
    bedOffZ = 1
)

private val FARM = BuildingDef(
    halfLen = 3, wallMat = Material.OAK_FENCE, roofMat = Material.AIR, wallHeight = 2,
    symmetricalFarm = true
)

private val SMITHY = BuildingDef(
    halfLen = 4, wallMat = Material.STONE_BRICKS, roofMat = Material.STONE_BRICK_SLAB,
    workstations = listOf(
        Workstation(-1, Material.BLAST_FURNACE),
        Workstation(0, Material.SMITHING_TABLE),
        Workstation(2, Material.GRINDSTONE)
    ),
    bedOffZ = 1
)

private val BELL = BuildingDef(
    halfLen = 2, wallMat = Material.COBBLESTONE, roofMat = Material.COBBLESTONE_SLAB, wallHeight = 3,
    workstations = listOf(Workstation(0, Material.LOOM)),
    bedOffZ = -1
)

private val BUILDING_SEQUENCE = listOf(HOUSE, FARM, SMITHY, BELL)
private val GAP = 24
private const val VILLAGE_SPACING = 300

private fun villageCenterForCell(seed: Long, cell: Int): Int {
    var h = (seed xor cell.toLong()).toInt()
    h = (h xor (h shr 13)) * 1274126177
    h = h xor (h shr 16)
    return cell * VILLAGE_SPACING + (h.toDouble() / Int.MAX_VALUE * 5).toInt()
}

private fun villageCenters(seed: Long): List<Int> {
    val centers = mutableListOf<Int>()
    for (cell in -8..8) centers.add(villageCenterForCell(seed, cell))
    return centers
}

fun generateVillageInChunk(
    data: ChunkGenerator.ChunkData,
    chunkX: Int, chunkZ: Int,
    seed: Long,
    surfaceLevels: Map<Int, Map<Int, Int>>
) {
    val worldChunkZ = chunkZ * 16

    for (centerZ in villageCenters(seed)) {
        val buildings = placeBuildings(centerZ)
        val firstZ = buildings.first().first
        val lastZ = buildings.last().second
        if (worldChunkZ + 15 < firstZ || worldChunkZ > lastZ) continue

        placeVillageInChunk(data, chunkX, worldChunkZ, firstZ, lastZ, centerZ, buildings, surfaceLevels)
    }
}

private fun placeVillageInChunk(
    data: ChunkGenerator.ChunkData,
    chunkX: Int, worldChunkZ: Int,
    firstZ: Int, lastZ: Int, centerZ: Int,
    buildings: List<Triple<Int, Int, BuildingDef>>,
    surfaceLevels: Map<Int, Map<Int, Int>>
) {
    // first pass: compute average floor height per building (chunk overlap only)
    val bldgFloors = mutableMapOf<Triple<Int, Int, BuildingDef>, Int>()
    for (b in buildings) {
        val (zS, zE, bldg) = b
        val coS = maxOf(zS, worldChunkZ)
        val coE = minOf(zE, worldChunkZ + 15)
        if (coS > coE) continue

        var sum = 0
        var count = 0
        for (wz in coS..coE) {
            val lz = wz and 15
            val y0 = surfaceLevels[0]?.get(lz) ?: continue
            val y1 = surfaceLevels[1]?.get(lz) ?: continue
            if (kotlin.math.abs(y0 - y1) > 1) { sum = -1; break }
            sum += (y0 + y1) / 2
            count++
        }
        if (sum < 0 || count == 0) continue

        val avgFloor = sum / count
        var flat = true
        for (wz in coS..coE) {
            val lz = wz and 15
            val y0 = surfaceLevels[0]?.get(lz) ?: 0
            val y1 = surfaceLevels[1]?.get(lz) ?: 0
            if (kotlin.math.abs((y0 + y1) / 2 - avgFloor) > 2) { flat = false; break }
        }
        if (!flat) continue

        bldgFloors[b] = avgFloor
    }
    if (bldgFloors.isEmpty()) return

    // second pass: place slices
    for (localX in 0..15) {
        val worldX = chunkX * 16 + localX
        if (worldX !in 0..1) continue
        for (localZ in 0..15) {
            val worldZ = worldChunkZ + localZ
            val b = buildings.find { worldZ in it.first..it.second } ?: continue
            val floorY = bldgFloors[b] ?: continue
            val midZ = (b.first + b.second) / 2
            val offZ = worldZ - midZ
            placeSlice(data, localX, localZ, b.third, offZ, floorY)
        }
    }
}

private fun placeBuildings(centerZ: Int): List<Triple<Int, Int, BuildingDef>> {
    val result = mutableListOf<Triple<Int, Int, BuildingDef>>()
    var offset = 0
    for (b in BUILDING_SEQUENCE) {
        val zLen = b.halfLen * 2 + 1
        result.add(Triple(centerZ + offset - b.halfLen, centerZ + offset + b.halfLen, b))
        offset += zLen + GAP
    }
    return result
}

private fun placeSlice(
    data: ChunkGenerator.ChunkData, localX: Int, localZ: Int,
    bldg: BuildingDef, offZ: Int, floorY: Int
) {
    clearVolume(data, localX, localZ, floorY)
    val absOz = kotlin.math.abs(offZ)
    val isEdge = absOz == bldg.halfLen

    if (bldg.symmetricalFarm) {
        placeFarmSlice(data, localX, localZ, bldg, offZ, absOz, isEdge, floorY)
        return
    }

    // x=0: door at edges with lintel, bed head/foot at bedOffZ/bedOffZ+1
    if (localX == 0) {
        setFloorX0(data, localX, localZ, bldg, floorY)
        if (isEdge) {
            placeDoor(data, localX, floorY + 1, localZ, offZ > 0)
            data.setBlock(localX, floorY + bldg.wallHeight, localZ, bldg.wallMat)
        } else if (bldg.bedOffZ != null) {
            if (offZ == bldg.bedOffZ) {
                placeBedPart(data, localX, floorY + 1, localZ, Bed.Part.HEAD)
            } else if (offZ == bldg.bedOffZ + 1) {
                placeBedPart(data, localX, floorY + 1, localZ, Bed.Part.FOOT)
            }
        }
        if (bldg.roofMat != Material.AIR) {
            placeRoof(data, localX, localZ, bldg, offZ, floorY)
        }
    } else {
        // x=1: wall at edges, workstations on ground
        placeFloorX1(data, localX, localZ, bldg, floorY)
        if (isEdge) {
            placeDoorArch(data, localX, localZ, bldg, floorY)
            placeRoof(data, localX, localZ, bldg, offZ, floorY)
        } else {
            val ws = bldg.workstations.find { it.zOffset == offZ }
            if (ws != null) {
                data.setBlock(localX, floorY + 1, localZ, ws.mat)
            }
            if (bldg.roofMat != Material.AIR) {
                placeRoof(data, localX, localZ, bldg, offZ, floorY)
            }
        }
    }
}

// ====== FLOORS ======

private fun setFloorX0(data: ChunkGenerator.ChunkData, localX: Int, localZ: Int, bldg: BuildingDef, floorY: Int) {
    if (bldg.wallMat == Material.OAK_LOG) data.setBlock(localX, floorY, localZ, Material.OAK_PLANKS)
    else if (bldg.wallMat == Material.STONE_BRICKS) data.setBlock(localX, floorY, localZ, Material.STONE_BRICKS)
    else if (bldg.wallMat == Material.COBBLESTONE) data.setBlock(localX, floorY, localZ, Material.STONE_BRICKS)
}

private fun placeFloorX1(data: ChunkGenerator.ChunkData, localX: Int, localZ: Int, bldg: BuildingDef, floorY: Int) {
    if (bldg.wallMat == Material.OAK_LOG) data.setBlock(localX, floorY, localZ, Material.OAK_PLANKS)
    else if (bldg.wallMat == Material.STONE_BRICKS) data.setBlock(localX, floorY, localZ, Material.STONE_BRICKS)
    else if (bldg.wallMat == Material.COBBLESTONE) data.setBlock(localX, floorY, localZ, Material.STONE_BRICKS)
}

// ====== FARM (symmetrical) ======

private fun placeFarmSlice(
    data: ChunkGenerator.ChunkData, localX: Int, localZ: Int,
    bldg: BuildingDef, offZ: Int, absOz: Int, isEdge: Boolean, floorY: Int
) {
    if (isEdge) {
        data.setBlock(localX, floorY, localZ, Material.GRASS_BLOCK)
        if (localX == 0 && offZ > 0) {
            data.setBlock(localX, floorY + 1, localZ, Material.COMPOSTER)
        }
    } else if (offZ == 0) {
        data.setBlock(localX, floorY, localZ, Material.WATER)
        data.setBlock(localX, floorY + 1, localZ, Material.WATER)
    } else {
        data.setBlock(localX, floorY, localZ, Material.FARMLAND)
        data.setBlock(localX, floorY + 1, localZ, Material.WHEAT)
    }
}

// ====== WALLS & ROOF ======

private fun placeWallStandard(
    data: ChunkGenerator.ChunkData, localX: Int, localZ: Int,
    bldg: BuildingDef, offZ: Int, floorY: Int
) {
    for (dy in 1..bldg.wallHeight) {
        data.setBlock(localX, floorY + dy, localZ, bldg.wallMat)
    }
    placeRoof(data, localX, localZ, bldg, offZ, floorY)
}

private fun placeDoorArch(data: ChunkGenerator.ChunkData, localX: Int, localZ: Int, bldg: BuildingDef, floorY: Int) {
    if (bldg.wallMat == Material.OAK_FENCE) {
        for (dy in 1..2) data.setBlock(localX, floorY + dy, localZ, Material.OAK_FENCE)
    } else {
        for (dy in 1..bldg.wallHeight) {
            data.setBlock(localX, floorY + dy, localZ, bldg.wallMat)
        }
    }
}

private fun placeDoor(data: ChunkGenerator.ChunkData, localX: Int, y: Int, localZ: Int, hingeLeft: Boolean) {
    val door = Material.OAK_DOOR.createBlockData() as Door
    door.facing = if (localX == 0) BlockFace.EAST else BlockFace.WEST
    door.hinge = if (hingeLeft) Door.Hinge.LEFT else Door.Hinge.RIGHT
    door.half = Bisected.Half.BOTTOM
    data.setBlock(localX, y, localZ, door)
    val top = door.clone() as Door
    top.half = Bisected.Half.TOP
    data.setBlock(localX, y + 1, localZ, top)
}

private fun placeBedPart(data: ChunkGenerator.ChunkData, x: Int, y: Int, z: Int, part: Bed.Part) {
    val bed = Material.RED_BED.createBlockData() as Bed
    bed.facing = BlockFace.NORTH
    bed.part = part
    data.setBlock(x, y, z, bed)
}

private fun placeWorkstation(
    data: ChunkGenerator.ChunkData, localX: Int, localZ: Int,
    bldg: BuildingDef, ws: Workstation, offZ: Int, floorY: Int
) {
    when (ws.mat) {
        Material.BELL -> {
            for (dy in 1..4) data.setBlock(localX, floorY + dy, localZ, Material.COBBLESTONE)
            data.setBlock(localX, floorY + 5, localZ, Material.BELL)
        }
        else -> {
            for (dy in 1..bldg.wallHeight) {
                data.setBlock(localX, floorY + dy, localZ, if (dy == bldg.wallHeight) ws.mat else bldg.wallMat)
            }
            placeRoof(data, localX, localZ, bldg, offZ, floorY)
        }
    }
}

private fun placeRoof(
    data: ChunkGenerator.ChunkData, localX: Int, localZ: Int,
    bldg: BuildingDef, offZ: Int, floorY: Int
) {
    if (bldg.roofMat == Material.AIR) return
    val roofY = floorY + bldg.wallHeight + 1

    if (bldg.hasPeaked && offZ == 0) {
        val stair = Material.OAK_STAIRS.createBlockData() as Stairs
        stair.facing = if (localX == 0) BlockFace.WEST else BlockFace.EAST
        data.setBlock(localX, roofY, localZ, stair)
    } else {
        val slab = bldg.roofMat.createBlockData() as Slab
        slab.type = Slab.Type.BOTTOM
        data.setBlock(localX, roofY, localZ, slab)
    }
}

private fun clearVolume(data: ChunkGenerator.ChunkData, localX: Int, localZ: Int, floorY: Int) {
    for (y in floorY + 1..floorY + 5) {
        val t = data.getType(localX, y, localZ)
        if (t != Material.AIR && t != Material.CAVE_AIR)
            data.setBlock(localX, y, localZ, Material.AIR)
    }
}

// ====== PUBLIC API ======

fun villageBuildingCenters(seed: Long): List<Int> {
    val result = mutableListOf<Int>()
    // only central 3 villages for spawning
    for (cell in -1..1) {
        val centerZ = villageCenterForCell(seed, cell)
        var offset = 0
        for (b in BUILDING_SEQUENCE) {
            val zLen = b.halfLen * 2 + 1
            result.add(centerZ + offset)
            offset += zLen + GAP
        }
    }
    return result
}
