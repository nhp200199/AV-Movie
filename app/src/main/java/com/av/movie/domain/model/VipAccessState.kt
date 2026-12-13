package com.av.movie.domain.model

data class VipAccessState(
    val isVip: Boolean = false,
    val grantedFeatures: Set<VipFeature> = emptySet()
) {
    fun hasAccess(feature: VipFeature): Boolean = feature in grantedFeatures
}