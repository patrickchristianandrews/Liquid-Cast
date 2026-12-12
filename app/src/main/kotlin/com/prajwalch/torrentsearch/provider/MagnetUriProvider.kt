// Upstream TorrentSearch, MIT, Copyright (c) 2026 Prajwal Chapagain. See TorrentSearch-LICENSE.txt.
// Pinned upstream: 86bcfaeeadb58468fdbb8bf772a5d4023eeb3750
package com.prajwalch.torrentsearch.provider

import com.prajwalch.torrentsearch.domain.model.MagnetUri

/**
 * A [SearchProvider] capable of resolving magnet URIs.
 *
 * Must be implemented by providers that return torrents with
 * [MagnetUri.RequiresFetch].
 */
interface MagnetUriProvider : SearchProvider {
    /**
     * Resolves and returns the magnet URI from the given [url].
     */
    suspend fun getMagnetUri(url: String): String
}