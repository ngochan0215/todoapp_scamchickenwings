package com.scamchickenwings.todoapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

// Figma "Bottom bar – spec" (5:975) and "Nav item" (3:414). The blue pill is one of the two places
// brand blue may appear (DESIGN.md: blue means "where you are").

private val BarHeight = 80.dp
private val PillWidth = 56.dp
private val PillHeight = 32.dp
private val ItemMinWidth = 64.dp
private val RuleWidth = 1.dp
private val FocusRingWidth = 2.dp
private const val PressedScale = 0.95f
private const val MaxLabelScale = 1.3f

/** Bottom navigation bar of the top-level screens (S01). It pads itself for the system navigation bar. */
@Composable
fun TodoBottomBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val rule = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val y = RuleWidth.toPx() / 2
                drawLine(rule, Offset(0f, y), Offset(size.width, y), RuleWidth.toPx())
            }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** One tab. The label is always shown, so the icon has no description of its own. */
@Composable
fun RowScope.TodoBottomBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes icon: Int,
    label: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val colors = TodoTheme.colors
    val scheme = MaterialTheme.colorScheme

    val pillColor by animateColorAsState(
        if (selected) colors.brandField else colors.brandField.copy(alpha = 0f),
        tween(Motion.QUICK), label = "pill",
    )
    val iconColor by animateColorAsState(
        if (selected) colors.onBrandField else scheme.onSurfaceVariant,
        tween(Motion.QUICK), label = "icon",
    )
    val pillScale by animateFloatAsState(if (pressed) PressedScale else 1f, tween(Motion.QUICK), label = "press")

    Column(
        modifier = Modifier
            .weight(1f)
            .widthIn(min = ItemMinWidth)
            // 80 dp, growing instead of clipping when the system font is large.
            .heightIn(min = BarHeight)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interaction,
                // Feedback is the pill scaling down, as in the spec, not a ripple.
                indication = null,
            )
            .padding(vertical = Spacing.x8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.x4, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .scale(pillScale)
                .size(PillWidth, PillHeight)
                .background(pillColor, TodoTheme.shapes.navPill)
                .then(
                    if (focused) Modifier.border(FocusRingWidth, scheme.primary, TodoTheme.shapes.navPill)
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = iconColor)
        }
        // Five words side by side: any larger and "Today" and "Todos" are both cut to "To…".
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MaxLabelScale)),
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = Spacing.x4),
                style = TodoTheme.type.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
