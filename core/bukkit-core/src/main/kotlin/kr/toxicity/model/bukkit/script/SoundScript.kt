/*
 * This source file is part of BetterModel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md file for full license text.
 */

package kr.toxicity.model.bukkit.script

import kr.toxicity.model.api.bukkit.platform.BukkitPlayer
import kr.toxicity.model.api.script.AnimationScript
import kr.toxicity.model.api.script.ScriptBuilder
import kr.toxicity.model.manager.ScriptManagerImpl
import kr.toxicity.model.util.toComponent
import kr.toxicity.model.util.warn
import org.bukkit.Location
import org.bukkit.SoundCategory

/**
 * The `sound` animation script: plays a sound at the model to everyone who sees it.
 *
 * In Blockbench, either add a **sound** keyframe on the effects track with the sound event id as
 * its effect (`minecraft:entity.ravager.roar`, `mymodels:ogre.roar`), or an **instruction** keyframe
 * `sound{id=<sound id>;volume=1;pitch=1;category=hostile}`. A sound keyframe's effect may carry the
 * same options after the id: `mymodels:ogre.roar;volume=2;pitch=0.8`. Volume and pitch default to 1,
 * the category to `hostile`.
 *
 * The sound comes from the model, not from the entity it is drawn on, so it plays even when that
 * entity is silent (`Entity.setSilent(true)` mutes the base mob's own vanilla sounds).
 */
object SoundScript {

    private val SOUND_ID = Regex("^([a-z0-9_.-]+:)?[a-z0-9_./-]+$")

    fun register() = ScriptManagerImpl.addBuilder("sound", ::build)

    internal fun build(data: ScriptBuilder.ScriptData): AnimationScript {
        val meta = data.metadata
        val id = (meta.asString("id") ?: data.args)?.trim()?.lowercase()
        if (id == null || !SOUND_ID.matches(id)) {
            warn("Invalid sound in a model's sound keyframe: ${id ?: "(no id)"}".toComponent())
            return AnimationScript.EMPTY
        }
        val volume = meta.asNumber("volume")?.toFloat() ?: 1F
        val pitch = meta.asNumber("pitch")?.toFloat() ?: 1F
        val category = meta.asString("category")?.let { name ->
            SoundCategory.entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        } ?: SoundCategory.HOSTILE
        return AnimationScript.of { tracker ->
            val at = tracker.location()
            tracker.pipeline.allPlayer().forEach { channel ->
                val player = (channel.player() as? BukkitPlayer)?.source() ?: return@forEach
                player.playSound(Location(player.world, at.x(), at.y(), at.z()), id, category, volume, pitch)
            }
        }
    }
}
