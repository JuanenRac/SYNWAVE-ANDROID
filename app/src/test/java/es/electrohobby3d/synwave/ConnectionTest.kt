// =============================================================================
// SYNWAVE - ConnectionTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionTest {
    @Test
    fun criticalOrdersNeedALiveConnection() {
        assertFalse(canSendCritical(Connection.NOT_CONNECTED))
        assertTrue(canSendCritical(Connection.CONNECTED))
    }
}
