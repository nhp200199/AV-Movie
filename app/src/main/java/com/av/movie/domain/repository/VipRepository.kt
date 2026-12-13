package com.av.movie.domain.repository

import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface VipRepository {
    val isVip: StateFlow<Boolean>
    val accessState: StateFlow<VipAccessState>
    fun hasAccess(feature: VipFeature): Boolean
    fun observeAccess(feature: VipFeature): Flow<Boolean>
}