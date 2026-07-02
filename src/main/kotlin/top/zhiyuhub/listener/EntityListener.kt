package top.zhiyuhub.listener

import org.bukkit.entity.Item
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.CreatureSpawnEvent
import org.bukkit.event.entity.EntityTeleportEvent
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.vehicle.VehicleMoveEvent
import top.zhiyuhub.config.Settings

class EntityListener(private val settings: Settings) : Listener {

    @EventHandler
    fun onVehicleMove(event: VehicleMoveEvent) {
        val to = event.to
        if (!settings.isInBounds(to.x)) {
            val clamped = to.clone()
            clamped.x = settings.clampX(to.x)
            event.vehicle.teleport(clamped)
        }
    }

    @EventHandler
    fun onEntityTeleport(event: EntityTeleportEvent) {
        val to = event.to ?: return
        if (!settings.isInBounds(to.x)) {
            val clamped = to.clone()
            clamped.x = settings.clampX(to.x)
            event.to = clamped
        }
    }

    @EventHandler
    fun onItemSpawn(event: ItemSpawnEvent) {
        val loc = event.location
        if (!settings.isInBounds(loc.x)) {
            val clamped = loc.clone()
            clamped.x = settings.clampX(loc.x)
            event.entity.teleport(clamped)
        }
    }

    @EventHandler
    fun onProjectileLaunch(event: ProjectileLaunchEvent) {
        val loc = event.entity.location
        if (!settings.isInBounds(loc.x)) {
            val clamped = loc.clone()
            clamped.x = settings.clampX(loc.x)
            event.entity.teleport(clamped)
        }
    }

    @EventHandler
    fun onProjectileHit(event: ProjectileHitEvent) {
        val hitEntity = event.hitEntity
        if (hitEntity != null && !settings.isInBounds(hitEntity.location.x)) {
            val clamped = hitEntity.location.clone()
            clamped.x = settings.clampX(hitEntity.location.x)
            hitEntity.teleport(clamped)
        }
    }

    @EventHandler
    fun onCreatureSpawn(event: CreatureSpawnEvent) {
        val loc = event.location
        if (!settings.isInBounds(loc.x)) {
            event.isCancelled = true
        }
    }
}
