package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * Represents a group of WiZ smart bulbs that can be controlled together.
 */
@Serializable
data class BulbGroup(
    val id: String, // Format: "group_[timestamp]"
    val name: String,
    val bulbMacs: List<String>,
    val homeId: String = "default",
    val iconType: BulbIconType = BulbIconType.CEILING
)
