package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable

/**
 * Shared content state that follows a seekable (predictive back) transition to its target bounds.
 * Android uses `DeferredTransitionBehavior.SeekToTarget` from androidx Compose Animation, which
 * Compose Multiplatform does not ship yet.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal expect fun SharedTransitionScope.rememberSeekableSharedContentState(
    key: Any,
): SharedTransitionScope.SharedContentState
