package com.klyx.v2.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.klyx.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs
import kotlin.math.roundToInt

internal val SettingsCardShape = RoundedCornerShape(20.dp)
private val PillShape = RoundedCornerShape(50)

@Composable
internal fun SettingsScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Surface(
        color = colors.surfaceContainerLowest,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (onBack != null) {
                    CircleHeaderButton(
                        icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Back",
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                }

                Text(
                    text = title,
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.Center),
                )

                if (onClose != null) {
                    CircleHeaderButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = "Close",
                        onClick = onClose,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun CircleHeaderButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun SettingsSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 6.dp, top = 6.dp),
    )
}

@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = SettingsCardShape,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
        modifier = Modifier.padding(horizontal = 18.dp),
    )
}

@Composable
internal fun SettingsNavRow(
    title: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    value: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(16.dp))
        }

        Text(
            text = title,
            style = typography.bodyLarge,
            fontWeight = FontWeight.Normal,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun SettingsInfoRow(
    title: String,
    value: String,
    icon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(16.dp))
        }

        Text(
            text = title,
            style = typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = value,
            style = typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = typography.bodyLarge,
                color = colors.onSurface,
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
internal fun <T> SettingsSegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return

    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "segmentedIndicatorIndex",
    )

    Surface(
        shape = PillShape,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            val count = options.size
            val segmentWidth = maxWidth / count
            val segmentWidthPx = constraints.maxWidth.toFloat() / count

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (segmentWidthPx * animatedIndex).roundToInt(),
                            y = 0,
                        )
                    }
                    .width(segmentWidth)
                    .height(40.dp)
                    .clip(PillShape)
                    .background(colors.surfaceContainerHighest),
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEach { option ->
                    val isSelected = option == selected
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                        label = "segmentText",
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(PillShape)
                            .clickable { onSelect(option) },
                    ) {
                        Text(
                            text = label(option),
                            style = typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val sliderState = rememberSliderState(
        value = clamped,
        steps = steps,
        trackRange = valueRange,
    )
    SideEffect(clamped) {
        if (sliderState.value != clamped) {
            sliderState.value = clamped
        }
    }

    val canDecrease = clamped > valueRange.start + 0.001f
    val canIncrease = clamped < valueRange.endInclusive - 0.001f
    val activeTrackColor = colors.primary
    val inactiveTrackColor = colors.surfaceContainerHighest
    val thumbColor = colors.onPrimary
    val activeTickColor = colors.onPrimary.copy(alpha = 0.45f)
    val inactiveTickColor = colors.onSurfaceVariant.copy(alpha = 0.35f)
    val thumbPath = MaterialShapes.Cookie9Sided.toPath()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = typography.bodyLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = colors.onSecondaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SliderStepButton(
                icon = Icons.Outlined.Remove,
                contentDescription = "Decrease $title",
                enabled = canDecrease,
                onClick = {
                    onValueChange((clamped - stepSize).coerceIn(valueRange.start, valueRange.endInclusive))
                },
            )

            Slider(
                state = sliderState,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                thumb = {
                    Spacer(Modifier.size(26.dp))
                },
                track = { state ->
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp),
                    ) {
                        val trackHeight = 26.dp.toPx()
                        val trackTop = (size.height - trackHeight) / 2f
                        val radius = trackHeight / 2f
                        val centerY = size.height / 2f
                        val usableWidth = (size.width - radius * 2f).coerceAtLeast(0f)
                        val fraction = state.coercedValueAsFraction.coerceIn(0f, 1f)
                        val thumbCenterX = radius + usableWidth * fraction
                        val activeWidth = (thumbCenterX + radius).coerceIn(trackHeight, size.width)
                        val thumbSize = 18.dp.toPx()
                        val rotationDeg = fraction * 360f

                        drawRoundRect(
                            color = inactiveTrackColor,
                            topLeft = Offset(0f, trackTop),
                            size = Size(size.width, trackHeight),
                            cornerRadius = CornerRadius(radius, radius),
                        )

                        drawRoundRect(
                            color = activeTrackColor,
                            topLeft = Offset(0f, trackTop),
                            size = Size(activeWidth, trackHeight),
                            cornerRadius = CornerRadius(radius, radius),
                        )

                        val tickCount = state.steps + 2
                        if (state.steps > 0 && tickCount <= 28) {
                            val tickRadius = 1.8.dp.toPx()
                            val thumbClearance = 14.dp.toPx()
                            for (i in 0 until tickCount) {
                                val tickFraction = i.toFloat() / (tickCount - 1).toFloat()
                                val tickX = radius + usableWidth * tickFraction
                                if (abs(tickX - thumbCenterX) < thumbClearance) continue
                                drawCircle(
                                    color = if (tickX < thumbCenterX) activeTickColor else inactiveTickColor,
                                    radius = tickRadius,
                                    center = Offset(tickX, centerY),
                                )
                            }
                        }

                        withTransform({
                            translate(
                                left = thumbCenterX - thumbSize / 2f,
                                top = centerY - thumbSize / 2f,
                            )
                            rotate(
                                degrees = rotationDeg,
                                pivot = Offset(thumbSize / 2f, thumbSize / 2f),
                            )
                            scale(
                                scaleX = thumbSize,
                                scaleY = thumbSize,
                                pivot = Offset.Zero,
                            )
                        }) {
                            drawPath(
                                path = thumbPath,
                                color = thumbColor,
                            )
                        }
                    }
                },
            )

            SliderStepButton(
                icon = Icons.Outlined.Add,
                contentDescription = "Increase $title",
                enabled = canIncrease,
                onClick = {
                    onValueChange((clamped + stepSize).coerceIn(valueRange.start, valueRange.endInclusive))
                },
            )
        }
    }
}

@Composable
private fun SliderStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(
                if (enabled) colors.surfaceContainerHighest else colors.surfaceContainer,
            )
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(16.dp),
        )
    }
}
