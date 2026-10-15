package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb

/**
 * Overlays a freshly-read protocol snapshot [read] onto this stored bulb, keeping every field the
 * read does not own:
 *
 * - user choices — alias, home, icon and especially [WizBulb.isHidden]: a hidden bulb must stay
 *   hidden across a refresh/discovery round-trip (restating the visibility here is what keeps the
 *   "hidden" surfaces — Quick Settings tile, widget, Device Controls — from resurrecting it);
 * - already-known capabilities — the protocol only reports them on a capability fetch, so a null
 *   in [read] must not erase what was known.
 *
 * A successful read also means the bulb answered, hence `isOnline = true`.
 *
 * Single definition for both merges ([BulbRefresher.refreshBulb] and
 * [DiscoveryCoordinator.discoverBulbs]) — as two hand-kept copies they both drifted the same way
 * and dropped `isHidden`. Any new user-owned field on [WizBulb] belongs here, once.
 */
fun WizBulb.refreshedFrom(read: WizBulb): WizBulb = read.copy(
    alias = alias,
    homeId = homeId,
    iconType = iconType,
    isHidden = isHidden,
    isOnline = true,
    hasRgb = read.hasRgb ?: hasRgb,
    hasTemp = read.hasTemp ?: hasTemp,
    cctRange = read.cctRange ?: cctRange,
    moduleName = read.moduleName ?: moduleName
)
