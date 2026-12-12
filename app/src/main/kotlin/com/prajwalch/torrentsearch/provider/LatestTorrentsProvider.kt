// Upstream TorrentSearch, MIT, Copyright (c) 2026 Prajwal Chapagain. See TorrentSearch-LICENSE.txt.
// Pinned upstream: 86bcfaeeadb58468fdbb8bf772a5d4023eeb3750
package com.prajwalch.torrentsearch.provider

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.Torrent

/**
 * A [SearchProvider] that can provide the latest/recent torrents.
 */
interface LatestTorrentsProvider : SearchProvider {
    /**
     * Fetches latest torrents of the given [category].
     */
    suspend fun getLastestTorrents(category: Category = Category.All): List<Torrent>
}
