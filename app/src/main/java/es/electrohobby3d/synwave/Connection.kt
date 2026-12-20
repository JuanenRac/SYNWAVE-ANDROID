// =============================================================================
// SYNWAVE - Connection.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

enum class Connection { NOT_CONNECTED, CONNECTED }

/** A critical order is sent only over a live connection; it is never kept to be sent later. */
fun canSendCritical(connection: Connection): Boolean = connection == Connection.CONNECTED
