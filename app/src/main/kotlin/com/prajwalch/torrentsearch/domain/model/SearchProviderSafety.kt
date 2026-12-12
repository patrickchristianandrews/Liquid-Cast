// Upstream TorrentSearch, MIT, Copyright (c) 2026 Prajwal Chapagain. See TorrentSearch-LICENSE.txt.
// Pinned upstream: 86bcfaeeadb58468fdbb8bf772a5d4023eeb3750
package com.prajwalch.torrentsearch.domain.model

import androidx.annotation.StringRes

/**
 * Provider safety indication.
 */
sealed interface SearchProviderSafety {
    /**
     * Provider is safe and trustworthy.
     */
    data object Safe : SearchProviderSafety

    /**
     * Provider is not safe and should be used carefully.
     */
    data class Unsafe(@StringRes val reason: Int) : SearchProviderSafety
}

/**
 * Returns `true` if the status is [SearchProviderSafety.Unsafe].
 */
fun SearchProviderSafety.isUnsafe(): Boolean = this is SearchProviderSafety.Unsafe