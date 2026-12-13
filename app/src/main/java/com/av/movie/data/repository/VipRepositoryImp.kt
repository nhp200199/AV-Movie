package com.av.movie.data.repository

import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import com.av.movie.domain.repository.VipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class VipRepositoryImp @Inject constructor(
    @Named("vip_enabled") isVip: Boolean
) : VipRepository {

    private val _isVip = MutableStateFlow(isVip)
    override val isVip: StateFlow<Boolean> = _isVip.asStateFlow()

    private val _accessState = MutableStateFlow(
        VipAccessState(
            isVip = isVip,
            grantedFeatures = if (isVip) VipFeature.entries.toSet() else emptySet()
        )
    )
    override val accessState: StateFlow<VipAccessState> = _accessState.asStateFlow()

    override fun hasAccess(feature: VipFeature): Boolean = _accessState.value.hasAccess(feature)

    override fun observeAccess(feature: VipFeature): Flow<Boolean> =
        accessState.map { it.hasAccess(feature) }
}