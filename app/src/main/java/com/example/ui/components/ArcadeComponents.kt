package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BirdSkin
import com.example.data.DailyMedal
import com.example.game.BirdState
import com.example.game.PixelArtRenderer
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.BrassShadow
import com.example.ui.theme.BronzeMedal
import com.example.ui.theme.CartridgeSlate
import com.example.ui.theme.CartridgeSlateBorder
import com.example.ui.theme.CartridgeSlateDeep
import com.example.ui.theme.CartridgeSlateRaised
import com.example.ui.theme.InkOutline
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.PlatinumMedal
import com.example.ui.theme.PressStartFontFamily
import com.example.ui.theme.SilverMedal

private val ButtonClipShape = RoundedCornerShape(8.dp)
private val PanelClipShape = RoundedCornerShape(10.dp)
private val ChipClipShape = RoundedCornerShape(6.dp)

fun medalColor(medal: DailyMedal): Color = when (medal) {
    DailyMedal.PLATINUM -> PlatinumMedal
    DailyMedal.GOLD -> BrassHighlight
    DailyMedal.SILVER -> SilverMedal
    DailyMedal.BRONZE -> BronzeMedal
    DailyMedal.NONE -> ParchmentMuted
}

/**
 * Tactile 16-bit cartridge panel with dark ink outline, hard stepped plinth shadow,
 * warm sunlit top bevel strip, and subtle corner brass rivets. Never stretches beyond content.
 */
@Composable
fun CartridgePanel(
    modifier: Modifier = Modifier,
    containerColor: Color = CartridgeSlate,
    borderColor: Color = CartridgeSlateBorder,
    accentRim: Color = BrassGold,
    showRivets: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val plinthColor = remember(containerColor) {
        Color(
            red = (containerColor.red * 0.45f).coerceIn(0f, 1f),
            green = (containerColor.green * 0.45f).coerceIn(0f, 1f),
            blue = (containerColor.blue * 0.45f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    Column(
        modifier = modifier
            .padding(bottom = 5.dp)
            .drawBehind {
                val r = 10.dp.toPx()
                val cr = CornerRadius(r, r)
                val plinth = 5.dp.toPx()
                val strokeW = 2.dp.toPx()

                // Hard 16-bit drop plinth
                drawRoundRect(
                    color = InkOutline,
                    topLeft = Offset(0f, plinth + 1.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = cr
                )
                drawRoundRect(
                    color = plinthColor,
                    topLeft = Offset(strokeW, plinth - 1.dp.toPx()),
                    size = Size(size.width - strokeW * 2f, size.height),
                    cornerRadius = cr
                )
                // Main panel face
                drawRoundRect(
                    color = containerColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = cr
                )
                // Top specular bevel strip
                drawRect(
                    color = Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(6.dp.toPx(), 2.dp.toPx()),
                    size = Size(size.width - 12.dp.toPx(), 2.5.dp.toPx())
                )
                // Inner border & crisp outer ink frame
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(strokeW, strokeW),
                    size = Size(size.width - strokeW * 2f, size.height - strokeW * 2f),
                    cornerRadius = CornerRadius(r - 2f, r - 2f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawRoundRect(
                    color = InkOutline,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = cr,
                    style = Stroke(width = strokeW)
                )

                if (showRivets) {
                    val rv = 3.5.dp.toPx()
                    val pad = 7.dp.toPx()
                    val corners = listOf(
                        Offset(pad, pad),
                        Offset(size.width - pad - rv, pad),
                        Offset(pad, size.height - pad - rv),
                        Offset(size.width - pad - rv, size.height - pad - rv)
                    )
                    for (c in corners) {
                        drawRect(InkOutline, Offset(c.x - 1f, c.y - 1f), Size(rv + 2f, rv + 2f))
                        drawRect(accentRim, c, Size(rv, rv))
                    }
                }
            }
            .clip(PanelClipShape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * 16-bit mechanical arcade button with physical 4dp press depression,
 * dark ink border, top specular gleam, and solid beveled plinth.
 */
@Composable
fun CartridgeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    faceColor: Color = BrassGold,
    plinthColor: Color = BrassShadow,
    contentColor: Color = InkOutline,
    icon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    minHeight: Dp = 50.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 3.dp else 0.dp,
        animationSpec = tween(durationMillis = 55),
        label = "cartridgePress"
    )

    val actualFace = if (enabled) faceColor else CartridgeSlateRaised
    val actualPlinth = if (enabled) plinthColor else CartridgeSlateDeep
    val actualText = if (enabled) contentColor else ParchmentMuted

    val baseMod = if (testTag != null) modifier.testTag(testTag) else modifier

    Box(
        modifier = baseMod
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = minHeight)
            .padding(bottom = 4.dp)
            .drawBehind {
                val r = 8.dp.toPx()
                val cr = CornerRadius(r, r)
                val plinth = 4.dp.toPx()
                val yShift = pressOffset.toPx()

                // Base plinth shadow (stays anchored)
                drawRoundRect(
                    color = InkOutline,
                    topLeft = Offset(0f, plinth + 1.dp.toPx()),
                    size = size,
                    cornerRadius = cr
                )
                drawRoundRect(
                    color = actualPlinth,
                    topLeft = Offset(1.5.dp.toPx(), plinth - 0.5.dp.toPx()),
                    size = Size(size.width - 3.dp.toPx(), size.height),
                    cornerRadius = cr
                )
                // Depressible button cap
                drawRoundRect(
                    color = actualFace,
                    topLeft = Offset(0f, yShift),
                    size = size,
                    cornerRadius = cr
                )
                // Sunlit top specular strip
                drawRect(
                    color = Color.White.copy(alpha = if (enabled) 0.34f else 0.08f),
                    topLeft = Offset(6.dp.toPx(), yShift + 2.5.dp.toPx()),
                    size = Size(size.width - 12.dp.toPx(), 3.dp.toPx())
                )
                // Bottom inner lip shadow
                drawRect(
                    color = InkOutline.copy(alpha = 0.22f),
                    topLeft = Offset(4.dp.toPx(), yShift + size.height - 5.dp.toPx()),
                    size = Size(size.width - 8.dp.toPx(), 3.dp.toPx())
                )
                // Crisp outer ink frame
                drawRoundRect(
                    color = InkOutline,
                    topLeft = Offset(0f, yShift),
                    size = size,
                    cornerRadius = cr,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            .clip(ButtonClipShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.3f)),
                onClick = onClick
            )
            .offset(y = pressOffset)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = actualText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = actualText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = actualText.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CartridgeMiniSwitch(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val baseMod = if (testTag != null) modifier.testTag(testTag) else modifier
    val bg = if (active) CartridgeSlateRaised else CartridgeSlateDeep
    val led = if (active) activeColor else CartridgeSlateBorder

    Row(
        modifier = baseMod
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 40.dp)
            .drawBehind {
                val cr = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(InkOutline, Offset(0f, 3.dp.toPx()), size, cr)
                drawRoundRect(bg, Offset.Zero, size, cr)
                drawRoundRect(
                    color = if (active) activeColor.copy(alpha = 0.75f) else CartridgeSlateBorder,
                    topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                    size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawRoundRect(InkOutline, Offset.Zero, size, cr, style = Stroke(width = 2.dp.toPx()))
            }
            .clip(ChipClipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(led, RoundedCornerShape(2.dp))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) ParchmentIvory else ParchmentMuted,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun CartridgeBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    textColor: Color = ParchmentIvory
) {
    Box(
        modifier = modifier
            .drawBehind {
                val cr = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(InkOutline, Offset(0f, 2.dp.toPx()), size, cr)
                drawRoundRect(CartridgeSlate, Offset.Zero, size, cr)
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawRoundRect(InkOutline, Offset.Zero, size, cr, style = Stroke(width = 1.5.dp.toPx()))
            }
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CoinCounterPill(
    coins: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .drawBehind {
                val cr = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(InkOutline, Offset(0f, 3.dp.toPx()), size, cr)
                drawRoundRect(CartridgeSlate, Offset.Zero, size, cr)
                drawRoundRect(
                    color = BrassGold,
                    topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                    size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawRoundRect(InkOutline, Offset.Zero, size, cr, style = Stroke(width = 2.dp.toPx()))
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.MonetizationOn,
            contentDescription = "Coins",
            tint = BrassHighlight,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = coins.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = BrassHighlight,
            maxLines = 1
        )
    }
}

/**
 * Crisp 16-bit layered logo text with deep ink drop shadow and warm parchment face.
 */
@Composable
fun PixelTitleText(
    text: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 26f,
    faceColor: Color = ParchmentIvory,
    rimColor: Color = BrassGold
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            fontFamily = PressStartFontFamily,
            fontSize = fontSizeSp.sp,
            color = InkOutline,
            modifier = Modifier.offset(x = 3.dp, y = 4.dp),
            maxLines = 1
        )
        Text(
            text = text,
            fontFamily = PressStartFontFamily,
            fontSize = fontSizeSp.sp,
            color = rimColor,
            modifier = Modifier.offset(x = 1.dp, y = 2.dp),
            maxLines = 1
        )
        Text(
            text = text,
            fontFamily = PressStartFontFamily,
            fontSize = fontSizeSp.sp,
            color = faceColor,
            maxLines = 1
        )
    }
}

@Composable
fun BirdSkinPreview(
    skin: BirdSkin,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(64.dp, 46.dp)) {
        val dummyBird = BirdState(
            x = size.width * 0.50f,
            y = size.height * 0.54f,
            wingPhase = 0.8f
        )
        PixelArtRenderer.drawBird(
            scope = this,
            bird = dummyBird,
            skin = skin,
            worldTime = 0f,
            previewScale = 0.82f
        )
    }
}
