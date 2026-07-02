package top.zhiyuhub.listener

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockFromToEvent
import org.bukkit.event.block.BlockPhysicsEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.block.BlockPistonExtendEvent
import org.bukkit.event.block.BlockPistonRetractEvent
import top.zhiyuhub.config.Settings

class BlockListener(private val settings: Settings) : Listener {

    @EventHandler
    fun onBlockPlace(event: BlockPlaceEvent) {
        val block = event.block
        if (!settings.isInBounds(block.x)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onBlockBreak(event: BlockBreakEvent) {
        val block = event.block
        if (!settings.isInBounds(block.x)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onBlockFromTo(event: BlockFromToEvent) {
        val toBlock = event.toBlock
        if (!settings.isInBounds(toBlock.x)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onPistonExtend(event: BlockPistonExtendEvent) {
        for (block in event.blocks) {
            if (!settings.isInBounds(block.x)) {
                event.isCancelled = true
                return
            }
        }
        val targetX = event.block.x + event.direction.modX * (event.blocks.size + 1)
        if (!settings.isInBounds(targetX)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onPistonRetract(event: BlockPistonRetractEvent) {
        for (block in event.blocks) {
            if (!settings.isInBounds(block.x)) {
                event.isCancelled = true
                return
            }
        }
    }

    @EventHandler
    fun onBlockPhysics(event: BlockPhysicsEvent) {
        val block = event.block
        if (!settings.isInBounds(block.x)) {
            event.isCancelled = true
        }
    }
}
