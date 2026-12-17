package com.av.movie.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VipAccessStateTest {

    @Test
    fun defaultState_isNotVipAndDeniesAllFeatures() {
        val state = VipAccessState()

        assertFalse(state.isVip)
        assertEquals(emptySet<VipFeature>(), state.grantedFeatures)
        assertFalse(state.hasAccess(VipFeature.THEME_SWITCHING))
        assertFalse(state.hasAccess(VipFeature.PREDICTIVE_BACK))
    }

    @Test
    fun grantedState_allowsOnlyGrantedFeatures() {
        val state = VipAccessState(
            isVip = true,
            grantedFeatures = setOf(VipFeature.THEME_SWITCHING)
        )

        assertTrue(state.isVip)
        assertTrue(state.hasAccess(VipFeature.THEME_SWITCHING))
        assertFalse(state.hasAccess(VipFeature.PREDICTIVE_BACK))
    }
}