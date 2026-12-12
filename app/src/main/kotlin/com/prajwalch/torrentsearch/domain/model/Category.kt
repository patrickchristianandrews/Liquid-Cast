// Upstream TorrentSearch, MIT, Copyright (c) 2026 Prajwal Chapagain. See TorrentSearch-LICENSE.txt.
// Pinned upstream: 86bcfaeeadb58468fdbb8bf772a5d4023eeb3750
package com.prajwalch.torrentsearch.domain.model

enum class Category(val isNSFW: Boolean = false) {
    All,
    Anime,
    Apps,
    Books,
    Games,
    Movies,
    Music,
    Porn(isNSFW = true),
    Series,
    Other,
}