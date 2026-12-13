package com.av.movie.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature

val LocalVipAccess = staticCompositionLocalOf { VipAccessState() }

/**
 * Gates VIP-only UI behind [LocalVipAccess]. Renders [vipContent] when [feature] is granted,
 * or [freeContent] (empty by default) otherwise.
 */
@Composable
fun VipGate(
    feature: VipFeature,
    freeContent: @Composable () -> Unit = {},
    vipContent: @Composable () -> Unit
) {
    if (LocalVipAccess.current.hasAccess(feature)) {
        vipContent()
    } else {
        freeContent()
    }
}