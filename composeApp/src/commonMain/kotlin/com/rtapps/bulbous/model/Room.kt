package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * A user-defined multi-bulb control entity inside a Home: commands sent to a Room fan out to its
 * member bulbs. A bulb belongs to exactly one Room — see [assignBulbs].
 */
@Serializable
data class Room(
    val id: String, // Format: "room_[timestamp]"
    val name: String,
    val bulbMacs: List<String> = emptyList(),
    val homeId: String = "default",
    val iconType: BulbIconType = BulbIconType.CEILING
)

/**
 * Assigns [bulbMacs] to the Room [roomId], enforcing "exactly one Room per Bulb": the macs are
 * removed from every other Room in the list. Unknown [roomId] leaves the list otherwise unchanged.
 */
fun List<Room>.assignBulbs(roomId: String, bulbMacs: List<String>): List<Room> {
    val macs = bulbMacs.distinct()
    return map { room ->
        if (room.id == roomId) room.copy(bulbMacs = macs)
        else room.copy(bulbMacs = room.bulbMacs.filterNot { it in macs })
    }
}
