package com.example.ui.combat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.DeepCrimson
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PoiseAmber
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating combat text overlay system displaying animated damage numbers,
 * critical hits, status alerts, and evasions during combat encounters.
 */
@Composable
fun FloatingCombatTextOverlay(
    floatingTexts: List<FloatingDamageText>,
    modifier: Modifier = Modifier,
    arenaWidth: Float = 1000f
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("floating_combat_text_overlay")
    ) {
        val containerWidthPx = constraints.maxWidth.toFloat()
        val containerHeightPx = constraints.maxHeight.toFloat()

        if (containerWidthPx > 0f && containerHeightPx > 0f) {
            floatingTexts.forEach { ft ->
                FloatingTextItem(
                    item = ft,
                    containerWidthPx = containerWidthPx,
                    containerHeightPx = containerHeightPx,
                    arenaWidth = arenaWidth
                )
            }
        }
    }
}

@Composable
private fun FloatingTextItem(
    item: FloatingDamageText,
    containerWidthPx: Float,
    containerHeightPx: Float,
    arenaWidth: Float
) {
    val progress = (1f - (item.life / item.maxLife.coerceAtLeast(0.01f))).coerceIn(0f, 1f)

    // Upward float and horizontal scatter velocity
    val xNorm = (item.x / arenaWidth).coerceIn(0.06f, 0.94f)
    val baseXPx = xNorm * containerWidthPx
    val baseYPx = item.y.coerceIn(0.12f, 0.88f) * containerHeightPx

    val driftY = -progress * 56.dp.value * 2.5f
    val driftX = item.velocityX * progress * 32.dp.value * 2.5f

    // Pop scale: bursts larger on spawn, settles, then fades
    val scale = when {
        item.isCritical -> when {
            progress < 0.20f -> 0.7f + (progress / 0.20f) * 0.75f // pop to 1.45x
            progress < 0.50f -> 1.45f - ((progress - 0.20f) / 0.30f) * 0.25f // settle at 1.20x
            else -> 1.20f
        }
        item.textType == CombatTextType.PLAYER_HIT -> when {
            progress < 0.15f -> 0.8f + (progress / 0.15f) * 0.40f
            else -> 1.1f
        }
        else -> when {
            progress < 0.18f -> 0.75f + (progress / 0.18f) * 0.35f
            else -> 1.0f
        }
    }

    // Alpha fade out in final 35% of lifetime
    val alpha = when {
        progress < 0.65f -> 1f
        else -> (1f - ((progress - 0.65f) / 0.35f)).coerceIn(0f, 1f)
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (baseXPx + driftX).toInt(),
                    y = (baseYPx + driftY).toInt()
                )
            }
            .graphicsLayer {
                this.alpha = alpha
                this.scaleX = scale
                this.scaleY = scale
            }
            .testTag("floating_text_${item.id}")
            .testTag("floating_text_item")
    ) {
        when (item.textType) {
            CombatTextType.CRITICAL_HIT -> CriticalDamageBadge(text = item.text)
            CombatTextType.PLAYER_HIT -> PlayerDamageBadge(text = item.text)
            CombatTextType.HEAL -> HealBadge(text = item.text)
            CombatTextType.PARRY -> TacticalStatusBadge(
                text = item.text,
                containerColor = TarnishedGold.copy(alpha = 0.22f),
                borderColor = TarnishedGold,
                textColor = TarnishedGold,
                icon = Icons.Filled.Bolt,
                tag = "floating_text_parry"
            )
            CombatTextType.BLOCKED -> TacticalStatusBadge(
                text = item.text,
                containerColor = StormIndigo.copy(alpha = 0.22f),
                borderColor = StormIndigo,
                textColor = AshenBone,
                icon = Icons.Filled.Shield,
                tag = "floating_text_blocked"
            )
            CombatTextType.EVADED -> TacticalStatusBadge(
                text = item.text,
                containerColor = MistCyan.copy(alpha = 0.22f),
                borderColor = MistCyan,
                textColor = MistCyan,
                icon = Icons.AutoMirrored.Filled.DirectionsRun,
                tag = "floating_text_evaded"
            )
            CombatTextType.STATUS -> TacticalStatusBadge(
                text = item.text,
                containerColor = BrightEmber.copy(alpha = 0.25f),
                borderColor = BrightEmber,
                textColor = BrightEmber,
                icon = Icons.Filled.Whatshot,
                tag = "floating_text_status"
            )
            CombatTextType.DAMAGE -> NormalDamageBadge(text = item.text)
        }
    }
}

@Composable
private fun CriticalDamageBadge(text: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .testTag("floating_text_crit")
            .semantics(mergeDescendants = true) {
                contentDescription = "Critical Hit: $text"
            }
    ) {
        // Critical hit radial spark canvas
        Canvas(modifier = Modifier.size(76.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val rayCount = 8
            for (i in 0 until rayCount) {
                val angle = Math.toRadians((i * (360.0 / rayCount)).toDouble())
                val rayLen = size.width * 0.44f
                val end = Offset(
                    x = (center.x + cos(angle) * rayLen).toFloat(),
                    y = (center.y + sin(angle) * rayLen).toFloat()
                )
                drawLine(
                    color = BrightEmber.copy(alpha = 0.35f),
                    start = center,
                    end = end,
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Surface(
            color = Color(0xFF261014).copy(alpha = 0.94f),
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(BrightEmber, TarnishedGold, CrimsonBlood)
                ),
                shape = RoundedCornerShape(10.dp)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Whatshot,
                    contentDescription = null,
                    tint = BrightEmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        shadow = Shadow(
                            color = BrightEmber.copy(alpha = 0.85f),
                            blurRadius = 6f
                        )
                    ),
                    color = TarnishedGold
                )
            }
        }
    }
}

@Composable
private fun NormalDamageBadge(text: String) {
    Surface(
        color = IronSurface.copy(alpha = 0.86f),
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
            .border(1.dp, CharcoalBorder, RoundedCornerShape(8.dp))
            .testTag("floating_text_damage")
            .semantics(mergeDescendants = true) {
                contentDescription = "Damage: $text"
            }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                shadow = Shadow(color = ObsidianBg, blurRadius = 4f)
            ),
            color = AshenBone,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun PlayerDamageBadge(text: String) {
    Surface(
        color = DeepCrimson.copy(alpha = 0.90f),
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 4.dp,
        modifier = Modifier
            .border(1.dp, CrimsonBlood, RoundedCornerShape(8.dp))
            .testTag("floating_text_player_hit")
            .semantics(mergeDescendants = true) {
                contentDescription = "Player Hit: $text"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = CrimsonBlood,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Black
                ),
                color = AshenBone
            )
        }
    }
}

@Composable
private fun HealBadge(text: String) {
    Surface(
        color = Color(0xFF10281A).copy(alpha = 0.90f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .border(1.dp, StaminaEmerald, RoundedCornerShape(8.dp))
            .testTag("floating_text_heal")
            .semantics(mergeDescendants = true) {
                contentDescription = "Healing: $text"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LocalDrink,
                contentDescription = null,
                tint = StaminaEmerald,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = StaminaEmerald
            )
        }
    }
}

@Composable
private fun TacticalStatusBadge(
    text: String,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .testTag(tag)
            .semantics(mergeDescendants = true) {
                contentDescription = text
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = textColor
            )
        }
    }
}
