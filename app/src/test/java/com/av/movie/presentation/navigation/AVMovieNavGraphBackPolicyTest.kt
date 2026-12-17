package com.av.movie.presentation.navigation

import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AVMovieNavGraphBackPolicyTest {

    @Test
    fun nonVipWithBackStack_interceptsBackWithoutPredictiveAnimation() {
        val result = shouldInterceptBackWithoutPredictiveAnimation(
            vipAccess = VipAccessState(isVip = false, grantedFeatures = emptySet()),
            canNavigateBack = true,
            isHostActive = true
        )

        assertTrue(result)
    }

    @Test
    fun vipWithPredictiveBack_doesNotInterceptBack() {
        val result = shouldInterceptBackWithoutPredictiveAnimation(
            vipAccess = VipAccessState(
                isVip = true,
                grantedFeatures = setOf(VipFeature.PREDICTIVE_BACK)
            ),
            canNavigateBack = true,
            isHostActive = true
        )

        assertFalse(result)
    }

    @Test
    fun rootDestinationOrInactiveHost_doesNotInterceptBack() {
        val nonVip = VipAccessState(isVip = false, grantedFeatures = emptySet())

        assertFalse(
            shouldInterceptBackWithoutPredictiveAnimation(
                vipAccess = nonVip,
                canNavigateBack = false,
                isHostActive = true
            )
        )
        assertFalse(
            shouldInterceptBackWithoutPredictiveAnimation(
                vipAccess = nonVip,
                canNavigateBack = true,
                isHostActive = false
            )
        )
    }
}