package top.zhiyuhub

import org.bukkit.Bukkit
import org.bukkit.GameRules
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.HandlerList
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.plugin.java.JavaPlugin
import top.zhiyuhub.config.Settings
import top.zhiyuhub.generator.TwoDChunkGenerator
import top.zhiyuhub.listener.BlockListener
import top.zhiyuhub.listener.EntityListener
import top.zhiyuhub.listener.PlayerListener
import java.io.File

class tdsurv : JavaPlugin() {

    lateinit var settings: Settings
        private set
    private lateinit var gameWorld: World

    override fun onEnable() {
        saveDefaultConfig()
        reloadConfig()
        settings = Settings(config)

        gameWorld = create2DWorld()
        setupWorld(gameWorld)
        registerListeners()
        logger.info("2dSurv enabled | X bounds: [${settings.minX}, ${settings.maxX}]")
    }

    override fun onDisable() {
        HandlerList.unregisterAll(this)
        logger.info("2dSurv disabled")
    }

    private fun create2DWorld(): World {
        val name = settings.worldName
        logger.info("Creating 2D world '$name'...")

        Bukkit.getWorld(name)?.let {
            Bukkit.unloadWorld(it, false)
            File(Bukkit.getWorldContainer(), name).deleteRecursively()
        }

        val gen = TwoDChunkGenerator(
            minX = settings.minX,
            maxX = settings.maxX,
            surfaceMin = settings.surfaceHeightMin,
            surfaceMax = settings.surfaceHeightMax,
            enableOres = settings.enableOres
        )

        val world = WorldCreator.name(name)
            .generator(gen)
            .createWorld()

        if (world == null) {
            throw IllegalStateException("Failed to create world '$name'")
        }

        logger.info("2D world '$name' created successfully")
        return world
    }

    private fun setupWorld(world: World) {
        world.setGameRule(GameRules.ADVANCE_TIME, true)
        world.setGameRule(GameRules.ADVANCE_WEATHER, true)
        world.setGameRule(GameRules.KEEP_INVENTORY, false)

        val sx = settings.clampX(world.spawnLocation.blockX)

        // spawn in gap after first building to avoid roofs
        val centers = top.zhiyuhub.generator.villageBuildingCenters(world.seed)
        val spawnZ = if (centers.isNotEmpty()) centers.first() + 8 else 0

        world.getChunkAt(sx shr 4, spawnZ shr 4).load()
        val top = world.getHighestBlockYAt(sx, spawnZ)
        world.setSpawnLocation(sx, top + 1, spawnZ)
        logger.info("Spawn set to ($sx, ${top + 1}, $spawnZ)")

        server.scheduler.runTaskLater(this, Runnable {
            spawnVillagers(world)
        }, 100L)
    }

    private fun spawnVillagers(world: World) {
        val buildingZs = top.zhiyuhub.generator.villageBuildingCenters(world.seed)
        val professions = listOf(
            org.bukkit.entity.Villager.Profession.FARMER,
            org.bukkit.entity.Villager.Profession.TOOLSMITH,
            org.bukkit.entity.Villager.Profession.WEAPONSMITH,
            org.bukkit.entity.Villager.Profession.CLERIC,
            org.bukkit.entity.Villager.Profession.LIBRARIAN,
            org.bukkit.entity.Villager.Profession.BUTCHER
        )

        for ((i, z) in buildingZs.withIndex()) {
            val chunk = world.getChunkAt(0, z shr 4)
            chunk.load()
            val y = world.getHighestBlockYAt(0, z) + 1
            val loc = org.bukkit.Location(world, 0.5, y.toDouble(), z.toDouble() + 0.5)

            val villager = world.spawn(loc, org.bukkit.entity.Villager::class.java)
            villager.profession = professions[i % professions.size]
            villager.setAI(true)
            villager.isInvulnerable = true
            logger.info("Spawned ${villager.profession} villager at (0, $y, $z)")
        }
    }

    private inner class WorldRedirector : Listener {
        @EventHandler
        fun onJoin(e: PlayerJoinEvent) {
            if (e.player.world.name != gameWorld.name) {
                logger.info("Teleporting ${e.player.name} to '${gameWorld.name}'...")
                e.player.teleport(gameWorld.spawnLocation)
            }
        }

        @EventHandler
        fun onRespawn(e: PlayerRespawnEvent) {
            e.respawnLocation = gameWorld.spawnLocation
        }
    }

    private fun registerListeners() {
        server.pluginManager.registerEvents(PlayerListener(settings), this)
        server.pluginManager.registerEvents(BlockListener(settings), this)
        server.pluginManager.registerEvents(EntityListener(settings), this)
        server.pluginManager.registerEvents(WorldRedirector(), this)
    }
}
