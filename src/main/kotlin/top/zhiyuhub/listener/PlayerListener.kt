package top.zhiyuhub.listener

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.event.player.PlayerTeleportEvent
import top.zhiyuhub.config.Settings

class PlayerListener(private val settings: Settings) : Listener {

    @EventHandler
    fun onPlayerMove(event: PlayerMoveEvent) {
        val to = event.to
        val from = event.from

        if (!settings.isInBounds(to.x)) {
            val clamped = to.clone()
            clamped.x = settings.clampX(to.x)

            if (from.blockX == clamped.blockX && from.blockZ == clamped.blockZ && from.blockY == clamped.blockY) {
                event.isCancelled = true
            } else {
                event.to = clamped
            }
        }
    }

    @EventHandler
    fun onPlayerTeleport(event: PlayerTeleportEvent) {
        val to = event.to
        if (!settings.isInBounds(to.x)) {
            val clamped = to.clone()
            clamped.x = settings.clampX(to.x)
            event.to = clamped
        }
    }


}
