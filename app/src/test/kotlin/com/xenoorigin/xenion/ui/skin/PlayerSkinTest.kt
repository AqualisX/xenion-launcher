package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class PlayerSkinTest {
    // UUID(0, k).hashCode() == k for small k, so these pick known slots of the game's 18 default skins
    @Test fun picksTheSameDefaultSkinAsTheGame() {
        assertEquals("slim" to "alex", PlayerSkin.defaultFor(UUID(0, 0)))
        assertEquals("slim" to "steve", PlayerSkin.defaultFor(UUID(0, 6)))
        assertEquals("wide" to "alex", PlayerSkin.defaultFor(UUID(0, 9)))
        assertEquals("wide" to "steve", PlayerSkin.defaultFor(UUID(0, 15)))
        assertEquals("wide" to "zuri", PlayerSkin.defaultFor(UUID(0, 17)))
        assertEquals("slim" to "alex", PlayerSkin.defaultFor(UUID(0, 18)))
    }

    @Test fun negativeHashesWrapLikeFloorMod() {
        assertEquals("wide" to "zuri", PlayerSkin.defaultFor(UUID(0, -1L and 0xFFFFFFFFL))) // hashCode -1 -> 17
    }

    @Test fun readsUndashedAndDashedUuids() {
        val id = UUID.nameUUIDFromBytes("OfflinePlayer:Kan".toByteArray())
        assertEquals(id, PlayerSkin.parseUuid(id.toString()))
        assertEquals(id, PlayerSkin.parseUuid(id.toString().replace("-", "")))
        assertNull(PlayerSkin.parseUuid("nope"))
    }

    @Test fun texturePathInTheGameJar() {
        assertEquals("assets/minecraft/textures/entity/player/wide/steve.png", PlayerSkin.entry("wide", "steve"))
    }
}
