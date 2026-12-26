package com.daymate.app.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.daymate.app.core.common.PersianDigits
import com.daymate.app.core.design.LocalDayMateGlass

/**
 * Ambient AMOLED glass canvas that renders ultra-soft turquoise & glacier-blue light blooms
 * behind pure black/ice surfaces so frosted glass panels have authentic depth and refraction.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalDayMateGlass.current
    val baseColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier.drawBehind {
            drawRect(color = baseColor)
            val w = size.width
            val h = size.height

            // Top-center subtle turquoise halo behind watch dial / headers
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.ambientPrimary, Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.14f),
                    radius = w * 0.72f
                ),
                center = Offset(w * 0.5f, h * 0.14f),
                radius = w * 0.72f
            )

            // Mid-edge glacier-blue refraction accent
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.ambientSecondary, Color.Transparent),
                    center = Offset(w * 0.90f, h * 0.56f),
                    radius = w * 0.60f
                ),
                center = Offset(w * 0.90f, h * 0.56f),
                radius = w * 0.60f
            )

            // Bottom ambient glow catching the frosted square navigation bar
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.ambientPrimary.copy(alpha = glass.ambientPrimary.alpha * 0.75f), Color.Transparent),
                    center = Offset(w * 0.30f, h * 0.96f),
                    radius = w * 0.68f
                ),
                center = Offset(w * 0.30f, h * 0.96f),
                radius = w * 0.68f
            )
        },
        content = content
    )
}

/**
 * Translucent frosted glass panel with directional specular border, subtle top sheen,
 * and guaranteed theme-matched [LocalContentColor] for all nested Text and Icon children.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false,
    accentBorder: Color? = null,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalDayMateGlass.current
    val fillBrush = Brush.verticalGradient(
        colors = if (strong) {
            listOf(glass.surfaceStrongTop, glass.surfaceStrongBottom)
        } else {
            listOf(glass.surfaceTop, glass.surfaceBottom)
        }
    )
    val borderBrush = if (accentBorder != null) {
        Brush.verticalGradient(
            colors = listOf(
                accentBorder.copy(alpha = 0.75f),
                accentBorder.copy(alpha = 0.28f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(glass.borderTop, glass.borderBottom)
        )
    }

    val boxModifier = Modifier
        .fillMaxWidth()
        .background(fillBrush, shape)
        .border(borderWidth, borderBrush, shape)
        .drawBehind {
            val sheenHeight = 1.5.dp.toPx()
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, glass.innerSheen, Color.Transparent)
                ),
                size = androidx.compose.ui.geometry.Size(size.width, sheenHeight)
            )
        }

    val contentColor = MaterialTheme.colorScheme.onSurface

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = Color.Transparent,
            contentColor = contentColor,
            modifier = modifier
        ) {
            Box(modifier = boxModifier) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    content()
                }
            }
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .then(boxModifier)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

/**
 * iOS-style inset grouped section header label placed cleanly above a glass group card.
 */
@Composable
fun IosSectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
    )
}

/**
 * iOS-style rounded-square tinted icon badge for Settings & grouped list rows.
 */
@Composable
fun IosIconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * iOS-style hairline inset divider matching grouped list geometry (starts past the icon badge).
 */
@Composable
fun IosInsetDivider(
    startPadding: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val glass = LocalDayMateGlass.current
    HorizontalDivider(
        modifier = modifier.padding(start = startPadding, end = 14.dp),
        thickness = 0.6.dp,
        color = if (glass.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    )
}

/**
 * iOS-style frosted segmented control with spring-animated selection surface
 * and guaranteed high-contrast theme colors on both dark and light modes.
 */
@Composable
fun <T> IosSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalDayMateGlass.current
    val trackColor = if (glass.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
    val activeFill = if (glass.isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.White
    val activeBorder = if (glass.isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(trackColor)
            .padding(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                val bg by animateColorAsState(
                    targetValue = if (selected) activeFill else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "seg_bg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) {
                        if (glass.isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "seg_fg"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg, RoundedCornerShape(9.dp))
                        .then(
                            if (selected) {
                                Modifier.border(0.8.dp, activeBorder, RoundedCornerShape(9.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true, color = MaterialTheme.colorScheme.primary),
                            onClick = { onSelect(option) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelProvider(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean iOS-style capsule switch with turquoise active track and crisp circular thumb.
 * Reserves a full 48dp minimum interactive touch target.
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalDayMateGlass.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else if (glass.isDark) {
            Color.White.copy(alpha = 0.18f)
        } else {
            Color.Black.copy(alpha = 0.14f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ios_switch_track"
    )
    // RTL-safe alignment: use Alignment.CenterStart/End via offset from Start
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f),
        label = "ios_switch_thumb"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (checked && glass.isDark) MaterialTheme.colorScheme.onPrimary else Color.White
                    )
            )
        }
    }
}

data class GlassNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * Square-cornered frosted glass bottom navigation bar tailored for Samsung One UI reachability
 * and gesture/3-button system navigation bar insets.
 */
@Composable
fun SquareGlassNavigationBar(
    items: List<GlassNavItem>,
    selectedRoute: String,
    onSelect: (GlassNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalDayMateGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(glass.navBarTop, glass.navBarBottom)
                ),
                shape = RectangleShape
            )
            .drawBehind {
                // Crisp luminous turquoise top specular edge separating glass bar from content
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            glass.borderBottom,
                            primary.copy(alpha = 0.55f),
                            glass.borderTop,
                            primary.copy(alpha = 0.55f),
                            glass.borderBottom
                        )
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { item ->
                val selected = item.route == selectedRoute
                val interactionSource = remember { MutableInteractionSource() }
                val activeShape = RoundedCornerShape(4.dp) // Crisp square aesthetic

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(activeShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(glass.navBarActiveBg, activeShape)
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                primary.copy(alpha = 0.72f),
                                                primary.copy(alpha = 0.22f)
                                            )
                                        ),
                                        shape = activeShape
                                    )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true, color = primary),
                            onClick = { onSelect(item) }
                        )
                        .testTag("nav_${item.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (selected) primary else muted,
                            modifier = Modifier.size(23.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) primary else muted,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                    // Minimal glowing square top indicator accent for active tab
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(28.dp)
                                .height(2.dp)
                                .background(primary, RectangleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint
            )
        }
    }
}

@Composable
fun NumberStepperField(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    usePersianDigits: Boolean = true,
    step: Int = 1
) {
    val glass = LocalDayMateGlass.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = glass.surfaceStrongTop,
            border = BorderStroke(1.dp, glass.borderTop)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (value - step >= min) onValueChange(value - step) else onValueChange(max) }
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "کاهش $label")
                }
                Text(
                    text = if (usePersianDigits) PersianDigits.toPersianTwoDigits(value) else "%02d".format(value),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = { if (value + step <= max) onValueChange(value + step) else onValueChange(min) }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "افزایش $label")
                }
            }
        }
    }
}
