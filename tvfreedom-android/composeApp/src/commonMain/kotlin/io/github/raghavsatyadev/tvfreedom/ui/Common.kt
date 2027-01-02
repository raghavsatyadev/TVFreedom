@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.EnergyTaskBanner
import io.github.raghavsatyadev.appkit.energy.EnergyVolumetricOrb
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy

/** High-contrast foreground/icon/border ink for [this] hue across Dark and Light Borealis surfaces. */
val EnergyHue.toneInk: Color
    @Composable get() = if (isDarkEnergy) darkInk else ink

/**
 * A screen: a transparent large flexible top bar over a StageLight canvas, then [content] as a lazy list.
 * The problem the last step hit (if any) and the step running now come first; nothing else is narrated.
 */
@Composable
fun Page(
    title: String,
    state: UiState,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    fab: Fab? = null,
    pinnedHeader: (@Composable () -> Unit)? = null,
    stageHue: EnergyHue? = null,
    content: LazyListScope.() -> Unit,
) {
    val list = rememberLazyListState()
    val fabExpanded by remember {
        derivedStateOf { !list.canScrollBackward || !list.canScrollForward }
    }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val appHue = LocalAppEnergyHue.current
    val resolvedHue = stageHue ?: when {
        state.notice?.isError == true && !state.busy -> EnergyHue.Coral
        state.busy -> EnergyHue.Cobalt
        else -> appHue
    }
    if (state.busy) SystemBack(enabled = true) {}
    EnergyScaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                subtitle = subtitle?.let { { Text(it) } },
                navigationIcon = {
                    if (onBack != null) {
                        EnergyIconButton(onClick = onBack, enabled = !state.busy) {
                            Icon(Icons.Back, "Back")
                        }
                    }
                },
                actions = actions,
                colors = energyTopBarColors(),
                scrollBehavior = scroll,
            )
        },
        bottomBar = { if (bottomBar != null) BottomBar(bottomBar) },
    ) { pad ->
        StageLight(hue = { resolvedHue }, gain = { 0.28f })
        Box(Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
                val notice = state.notice
                if (notice != null && notice.text.isNotEmpty() && !state.busy) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Notice(notice)
                    }
                }
                if (state.busy && state.headline.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Working(state.headline, state.status)
                    }
                }
                if (pinnedHeader != null) {
                    pinnedHeader()
                }
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = pad.calculateBottomPadding() + if (fab != null) 96.dp else 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content()
                }
            }
            if (fab != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 20.dp),
                ) {
                    if (fabExpanded) {
                        EnergyButton(onClick = fab.onClick) {
                            Icon(fab.icon, fab.text, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(fab.text)
                        }
                    } else {
                        EnergyVolumetricOrb(onClick = fab.onClick, active = true, size = 56.dp) {
                            Icon(fab.icon, fab.text, Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * A screen's main action as a floating button, for screens where a fixed bar would cover too much.
 */
class Fab(val text: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun BottomBar(content: @Composable () -> Unit) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) { content() }
    }
}

/**
 * What is running now: a bioluminescent EnergyTaskBanner with headline and detail.
 */
@Composable
fun Working(headline: String, detail: String) {
    EnergyTaskBanner(
        title = headline,
        subtitle = detail,
        progress = null,
        active = true,
        hue = EnergyHue.Cobalt,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Something the user has to know or act on: a failure, or a confirmation of a finished step. */
@Composable
fun Notice(notice: NoticeMessage, modifier: Modifier = Modifier) {
    Notice(text = notice.text, isError = notice.isError, modifier = modifier)
}

/** Something the user has to know or act on: a failure, or a confirmation of a finished step. */
@Composable
fun Notice(text: String, isError: Boolean = true, modifier: Modifier = Modifier) {
    var expanded by remember(text) { mutableStateOf(false) }
    var hasOverflow by remember(text) { mutableStateOf(false) }
    val hue = if (isError) EnergyHue.Coral else EnergyHue.Emerald
    val accent = if (isDarkEnergy) hue.darkInk else hue.ink
    val icon = if (isError) Icons.Error else Icons.Done
    val canToggle = hasOverflow || expanded

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .then(
                if (canToggle) {
                    Modifier.clickable(
                        onClickLabel = if (expanded) "Collapse notice" else "Expand notice",
                    ) {
                        expanded = !expanded
                    }
                } else {
                    Modifier
                },
            ),
        shape = MaterialTheme.shapes.large,
        hue = hue,
        glow = { 0.45f },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(16.dp),
            verticalAlignment = if (expanded) Alignment.Top else Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = accent)
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result -> if (!expanded) hasOverflow = result.hasVisualOverflow },
            )
            if (canToggle) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Up else Icons.Expand,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = accent.copy(alpha = 0.85f),
                )
            }
        }
    }
}

/** An outcome: a volumetric orb with a tick or warning, a headline and one line. */
@Composable
fun OutcomeView(ok: Boolean, headline: String, body: String) {
    val hue = if (ok) EnergyHue.Emerald else EnergyHue.Coral
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EnergyVolumetricOrb(onClick = null, active = true, hue = hue, size = 76.dp) {
            Icon(if (ok) Icons.Done else Icons.Error, null, Modifier.size(34.dp))
        }
        Text(headline, style = MaterialTheme.typography.headlineSmall)
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Volumetric circular emblem for positive / caution callouts. */
@Composable
fun ShapeBadge(
    icon: ImageVector,
    @Suppress("UNUSED_PARAMETER") container: Color,
    @Suppress("UNUSED_PARAMETER") content: Color,
    cookie: Boolean = true,
    size: Int = 96,
) {
    val hue = if (cookie) EnergyHue.Emerald else EnergyHue.Gold
    EnergyVolumetricOrb(onClick = null, active = true, hue = hue, size = size.dp) {
        Icon(icon, null, Modifier.size((size * 0.44).dp))
    }
}

/** A luminous section label above a group of list items. */
@Composable
fun GroupLabel(text: String, hue: EnergyHue = LocalAppEnergyHue.current) {
    EnergySectionHeader(
        title = text,
        hue = hue,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** Semantic EnergyBadge for Safe / Caution / Blocked TV package classifications. */
@Composable
fun PackageSafetyBadge(kind: PackageSafetyKind, label: String, modifier: Modifier = Modifier) {
    val hue = when (kind) {
        PackageSafetyKind.SAFE -> EnergyHue.Emerald
        PackageSafetyKind.CAUTION -> EnergyHue.Gold
        PackageSafetyKind.BLOCKED -> EnergyHue.Coral
    }
    EnergyBadge(modifier = modifier, hue = hue) {
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

/** Connected corner shape for item [i] of [n] in a grouped glass list. */
fun segShape(i: Int, n: Int): CornerBasedShape {
    val outer = 20.dp
    val inner = 6.dp
    if (n <= 1) return RoundedCornerShape(outer)
    return when (i) {
        0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        n - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/** Quiet smoked-glass segmented list row replacing stock Material 3 SegmentedListItem. */
@Composable
fun TvGlassRow(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    hue: EnergyHue? = null,
    glow: Float = 0.35f,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassPanel(
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.50f),
        shape = segShape(index, count),
        onClick = if (enabled) onClick else null,
        hue = hue,
        glow = { if (hue != null) glow else 0f },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (leadingContent != null) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                    Box(contentAlignment = Alignment.Center) { leadingContent() }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.bodyLarge,
                    LocalContentColor provides scheme.onSurface,
                ) {
                    content()
                }
                if (supportingContent != null) {
                    CompositionLocalProvider(
                        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                        LocalContentColor provides scheme.onSurfaceVariant,
                    ) {
                        supportingContent()
                    }
                }
            }
            if (trailingContent != null) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                    Box(contentAlignment = Alignment.Center) { trailingContent() }
                }
            }
        }
    }
}

/** Quiet smoked-glass toggle row with a luminous EnergySwitch. */
@Composable
fun TvToggleRow(
    index: Int,
    count: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hue: EnergyHue = LocalAppEnergyHue.current,
    leadingContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    TvGlassRow(
        index = index,
        count = count,
        modifier = modifier
            .clip(segShape(index, count))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        onClick = null,
        enabled = enabled,
        hue = if (checked) hue else null,
        glow = 0.25f,
        leadingContent = leadingContent,
        supportingContent = supportingContent,
        trailingContent = {
            EnergySwitch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                hue = hue,
            )
        },
        content = content,
    )
}

@Preview(name = "Working dark", showBackground = true)
@Composable
fun WorkingPreview() {
    TvFreedomTheme(darkTheme = true) { Working(headline = "Removing bloatware", detail = "12 of 40 apps") }
}

@Preview(name = "Working light", showBackground = true)
@Composable
private fun WorkingLightPreview() {
    TvFreedomTheme(darkTheme = false) { Working(headline = "Removing bloatware", detail = "12 of 40 apps") }
}

@Preview(name = "Notice error dark", showBackground = true)
@Composable
fun NoticePreview() {
    TvFreedomTheme(darkTheme = true) { Notice("Turn on USB debugging on the TV, then try again.") }
}

@Preview(name = "Notice success light", showBackground = true)
@Composable
fun NoticeSuccessPreview() {
    TvFreedomTheme(darkTheme = false) { Notice("Private DNS set to dns.adguard-dns.com.", isError = false) }
}
