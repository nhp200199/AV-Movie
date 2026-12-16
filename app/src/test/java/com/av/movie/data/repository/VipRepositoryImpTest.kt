package com.av.movie.data.repository

import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VipRepositoryImpTest {

    @Test
    fun vipDisabled_deniesAccessAndEmitsEmptyEntitlements() = runBlocking {
        val repository = VipRepositoryImp(isVip = false)

        assertFalse(repository.isVip.value)
        assertEquals(
            VipAccessState(isVip = false, grantedFeatures = emptySet()),
            repository.accessState.value
        )
        assertFalse(repository.hasAccess(VipFeature.THEME_SWITCHING))
        assertFalse(repository.observeAccess(VipFeature.THEME_SWITCHING).first())
        assertFalse(repository.hasAccess(VipFeature.PREDICTIVE_BACK))
        assertFalse(repository.observeAccess(VipFeature.PREDICTIVE_BACK).first())
    }

    @Test
    fun vipEnabled_grantsAllVipFeatures() = runBlocking {
        val repository = VipRepositoryImp(isVip = true)

        assertTrue(repository.isVip.value)
        assertEquals(
            VipAccessState(isVip = true, grantedFeatures = VipFeature.entries.toSet()),
            repository.accessState.value
        )
        assertTrue(repository.hasAccess(VipFeature.THEME_SWITCHING))
        assertTrue(repository.observeAccess(VipFeature.THEME_SWITCHING).first())
        assertTrue(repository.hasAccess(VipFeature.PREDICTIVE_BACK))
        assertTrue(repository.observeAccess(VipFeature.PREDICTIVE_BACK).first())
    }
}