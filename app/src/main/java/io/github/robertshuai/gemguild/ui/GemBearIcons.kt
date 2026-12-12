package io.github.robertshuai.gemguild.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.robertshuai.gemguild.core.GemColor
import io.github.robertshuai.gemguild.core.TokenType

@Composable
fun GemVectorIcon(color: GemColor, size: Dp = 14.dp, modifier: Modifier = Modifier) {
    TokenVectorIcon(token = color.toTokenType(), size = size, modifier = modifier)
}

@Composable
fun TokenVectorIcon(token: TokenType, size: Dp = 14.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = (w * 0.08f).coerceAtLeast(1f)

        when (token) {
            TokenType.CRIMSON -> {
                // 绯莓晶: Multifaceted diamond-cut ruby
                val outer = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    lineTo(w * 0.92f, h * 0.44f)
                    lineTo(w * 0.50f, h * 0.94f)
                    lineTo(w * 0.08f, h * 0.44f)
                    close()
                }
                drawPath(outer, Color(0xFFFB7185))
                val lowerFacet = Path().apply {
                    moveTo(w * 0.08f, h * 0.44f)
                    lineTo(w * 0.92f, h * 0.44f)
                    lineTo(w * 0.50f, h * 0.94f)
                    close()
                }
                drawPath(lowerFacet, Color(0xFFBE123C))
                val innerTable = Path().apply {
                    moveTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.72f, h * 0.44f)
                    lineTo(w * 0.50f, h * 0.74f)
                    lineTo(w * 0.28f, h * 0.44f)
                    close()
                }
                drawPath(innerTable, Color(0xFFFFE4E6).copy(alpha = 0.55f))
                drawPath(outer, Color.White.copy(alpha = 0.85f), style = Stroke(width = strokeW))
            }

            TokenType.AZURE -> {
                // 冰海晶: Royal teardrop / shield-cut sapphire
                val drop = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    cubicTo(w * 0.86f, h * 0.36f, w * 0.92f, h * 0.62f, w * 0.78f, h * 0.82f)
                    cubicTo(w * 0.65f, h * 0.96f, w * 0.35f, h * 0.96f, w * 0.22f, h * 0.82f)
                    cubicTo(w * 0.08f, h * 0.62f, w * 0.14f, h * 0.36f, w * 0.50f, h * 0.06f)
                    close()
                }
                drawPath(drop, Color(0xFF38BDF8))
                val deepFacet = Path().apply {
                    moveTo(w * 0.50f, h * 0.28f)
                    lineTo(w * 0.78f, h * 0.76f)
                    lineTo(w * 0.50f, h * 0.91f)
                    lineTo(w * 0.22f, h * 0.76f)
                    close()
                }
                drawPath(deepFacet, Color(0xFF1D4ED8))
                drawCircle(
                    color = Color.White.copy(alpha = 0.7f),
                    radius = w * 0.11f,
                    center = Offset(w * 0.38f, h * 0.42f)
                )
                drawPath(drop, Color.White.copy(alpha = 0.85f), style = Stroke(width = strokeW))
            }

            TokenType.EMERALD -> {
                // 翠竹晶: Chamfered octagon emerald step-cut
                val oct = Path().apply {
                    moveTo(w * 0.30f, h * 0.08f)
                    lineTo(w * 0.70f, h * 0.08f)
                    lineTo(w * 0.90f, h * 0.28f)
                    lineTo(w * 0.90f, h * 0.72f)
                    lineTo(w * 0.70f, h * 0.92f)
                    lineTo(w * 0.30f, h * 0.92f)
                    lineTo(w * 0.10f, h * 0.72f)
                    lineTo(w * 0.10f, h * 0.28f)
                    close()
                }
                drawPath(oct, Color(0xFF34D399))
                val bottomShade = Path().apply {
                    moveTo(w * 0.10f, h * 0.72f)
                    lineTo(w * 0.90f, h * 0.28f)
                    lineTo(w * 0.90f, h * 0.72f)
                    lineTo(w * 0.70f, h * 0.92f)
                    lineTo(w * 0.30f, h * 0.92f)
                    close()
                }
                drawPath(bottomShade, Color(0xFF047857))
                drawRoundRect(
                    color = Color(0xFFD1FAE5).copy(alpha = 0.65f),
                    topLeft = Offset(w * 0.28f, h * 0.25f),
                    size = Size(w * 0.44f, h * 0.50f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                )
                drawPath(oct, Color.White.copy(alpha = 0.85f), style = Stroke(width = strokeW))
            }

            TokenType.VIOLET -> {
                // 星紫晶: Six-sided hexagonal amethyst crystal prism
                val hex = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    lineTo(w * 0.88f, h * 0.27f)
                    lineTo(w * 0.88f, h * 0.73f)
                    lineTo(w * 0.50f, h * 0.94f)
                    lineTo(w * 0.12f, h * 0.73f)
                    lineTo(w * 0.12f, h * 0.27f)
                    close()
                }
                drawPath(hex, Color(0xFFA78BFA))
                val rightShade = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    lineTo(w * 0.88f, h * 0.27f)
                    lineTo(w * 0.88f, h * 0.73f)
                    lineTo(w * 0.50f, h * 0.94f)
                    lineTo(w * 0.50f, h * 0.50f)
                    close()
                }
                drawPath(rightShade, Color(0xFF6D28D9))
                val innerHex = Path().apply {
                    moveTo(w * 0.50f, h * 0.22f)
                    lineTo(w * 0.73f, h * 0.36f)
                    lineTo(w * 0.73f, h * 0.64f)
                    lineTo(w * 0.50f, h * 0.78f)
                    lineTo(w * 0.27f, h * 0.64f)
                    lineTo(w * 0.27f, h * 0.36f)
                    close()
                }
                drawPath(innerHex, Color(0xFFEDE9FE).copy(alpha = 0.55f))
                drawPath(hex, Color.White.copy(alpha = 0.85f), style = Stroke(width = strokeW))
            }

            TokenType.PEARL -> {
                // 霜月晶: Luminous silver-white moon diamond with 4-point star glint
                val cushion = Path().apply {
                    moveTo(w * 0.22f, h * 0.12f)
                    lineTo(w * 0.78f, h * 0.12f)
                    lineTo(w * 0.90f, h * 0.34f)
                    lineTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.10f, h * 0.34f)
                    close()
                }
                drawPath(cushion, Color(0xFFE2E8F0))
                val lower = Path().apply {
                    moveTo(w * 0.10f, h * 0.34f)
                    lineTo(w * 0.90f, h * 0.34f)
                    lineTo(w * 0.50f, h * 0.90f)
                    close()
                }
                drawPath(lower, Color(0xFF94A3B8))
                val star = Path().apply {
                    moveTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.56f, h * 0.36f)
                    lineTo(w * 0.74f, h * 0.42f)
                    lineTo(w * 0.56f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.66f)
                    lineTo(w * 0.44f, h * 0.48f)
                    lineTo(w * 0.26f, h * 0.42f)
                    lineTo(w * 0.44f, h * 0.36f)
                    close()
                }
                drawPath(star, Color.White)
                drawPath(cushion, Color.White, style = Stroke(width = strokeW))
            }

            TokenType.GOLD -> {
                // 蜜珀金: Royal Honey-Gold Bear-Paw Coin!
                drawCircle(color = Color(0xFFFDE047), radius = w * 0.45f, center = Offset(w * 0.50f, h * 0.50f))
                drawCircle(color = Color(0xFFF59E0B), radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.50f))
                drawCircle(
                    color = Color(0xFF78350F).copy(alpha = 0.7f),
                    radius = w * 0.45f,
                    center = Offset(w * 0.50f, h * 0.50f),
                    style = Stroke(width = strokeW)
                )
                // Bear Paw Pad + 4 Cute Toes
                val pawColor = Color(0xFF78350F)
                drawOval(
                    color = pawColor,
                    topLeft = Offset(w * 0.34f, h * 0.49f),
                    size = Size(w * 0.32f, h * 0.24f)
                )
                drawCircle(color = pawColor, radius = w * 0.070f, center = Offset(w * 0.28f, h * 0.41f))
                drawCircle(color = pawColor, radius = w * 0.075f, center = Offset(w * 0.42f, h * 0.31f))
                drawCircle(color = pawColor, radius = w * 0.075f, center = Offset(w * 0.58f, h * 0.31f))
                drawCircle(color = pawColor, radius = w * 0.070f, center = Offset(w * 0.72f, h * 0.41f))
            }
        }
    }
}

@Composable
fun BearCrownIcon(size: Dp = 14.dp, tint: Color = Color(0xFFFBBF24), modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val crown = Path().apply {
            moveTo(w * 0.14f, h * 0.78f)
            lineTo(w * 0.10f, h * 0.30f)
            lineTo(w * 0.32f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.50f)
            lineTo(w * 0.90f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.78f)
            close()
        }
        drawPath(crown, tint)
        drawRoundRect(
            color = Color(0xFFD97706),
            topLeft = Offset(w * 0.14f, h * 0.74f),
            size = Size(w * 0.72f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
        drawCircle(color = Color(0xFFE11D48), radius = w * 0.09f, center = Offset(w * 0.50f, h * 0.58f))
    }
}

@Composable
fun BearPatronIcon(size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val fur = Color(0xFFD99A4E)
        val muzzle = Color(0xFF9C8279)
        // Tall upright oblong ears (matching reference bear!)
        drawRoundRect(
            color = fur,
            topLeft = Offset(w * 0.22f, h * 0.08f),
            size = Size(w * 0.13f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        drawRoundRect(
            color = fur,
            topLeft = Offset(w * 0.65f, h * 0.08f),
            size = Size(w * 0.13f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        // Tiny tilted golden crown between ears
        val crown = Path().apply {
            moveTo(w * 0.36f, h * 0.21f)
            lineTo(w * 0.38f, h * 0.05f)
            lineTo(w * 0.45f, h * 0.13f)
            lineTo(w * 0.50f, h * 0.02f)
            lineTo(w * 0.55f, h * 0.13f)
            lineTo(w * 0.62f, h * 0.05f)
            lineTo(w * 0.64f, h * 0.21f)
            close()
        }
        drawPath(crown, Color(0xFFFBBF24))
        // Pear-shaped chubby head (wider cheeks)
        drawOval(color = fur, topLeft = Offset(w * 0.20f, h * 0.18f), size = Size(w * 0.60f, h * 0.50f))
        drawOval(color = fur, topLeft = Offset(w * 0.10f, h * 0.38f), size = Size(w * 0.80f, h * 0.56f))
        // Twin tall cream-white oval eye patches
        drawOval(color = Color(0xFFFFFBEB), topLeft = Offset(w * 0.27f, h * 0.25f), size = Size(w * 0.21f, h * 0.27f))
        drawOval(color = Color(0xFFFFFBEB), topLeft = Offset(w * 0.52f, h * 0.25f), size = Size(w * 0.21f, h * 0.27f))
        // Excited slightly cross-eyed aqua-ringed pupils
        drawCircle(color = Color(0xFF5EEAD4), radius = w * 0.065f, center = Offset(w * 0.40f, h * 0.41f))
        drawCircle(color = Color(0xFF5EEAD4), radius = w * 0.065f, center = Offset(w * 0.60f, h * 0.41f))
        drawCircle(color = Color(0xFF0F172A), radius = w * 0.042f, center = Offset(w * 0.41f, h * 0.41f))
        drawCircle(color = Color(0xFF0F172A), radius = w * 0.042f, center = Offset(w * 0.59f, h * 0.41f))
        // Wide greyish-taupe muzzle & big goofy open grin
        drawOval(color = muzzle, topLeft = Offset(w * 0.18f, h * 0.50f), size = Size(w * 0.64f, h * 0.41f))
        val mouth = Path().apply {
            moveTo(w * 0.30f, h * 0.65f)
            lineTo(w * 0.70f, h * 0.65f)
            cubicTo(w * 0.68f, h * 0.85f, w * 0.32f, h * 0.85f, w * 0.30f, h * 0.65f)
            close()
        }
        drawPath(mouth, Color(0xFF4C1D24))
        // Big slate-blue-grey oval nose
        drawOval(color = Color(0xFF64748B), topLeft = Offset(w * 0.36f, h * 0.47f), size = Size(w * 0.28f, h * 0.14f))
    }
}

@Composable
fun TierBadgeIcon(tier: Int, size: Dp = 14.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val color = when (tier) {
            1 -> Color(0xFF34D399)
            2 -> Color(0xFF38BDF8)
            else -> Color(0xFFFBBF24)
        }
        fun drawSpire(cx: Float, topY: Float, halfW: Float) {
            val p = Path().apply {
                moveTo(cx, topY)
                lineTo(cx + halfW, h * 0.55f)
                lineTo(cx + halfW * 0.7f, h * 0.88f)
                lineTo(cx - halfW * 0.7f, h * 0.88f)
                lineTo(cx - halfW, h * 0.55f)
                close()
            }
            drawPath(p, color)
        }
        when (tier) {
            1 -> drawSpire(w * 0.50f, h * 0.14f, w * 0.24f)
            2 -> {
                drawSpire(w * 0.34f, h * 0.22f, w * 0.18f)
                drawSpire(w * 0.66f, h * 0.12f, w * 0.20f)
            }
            else -> {
                drawSpire(w * 0.24f, h * 0.28f, w * 0.15f)
                drawSpire(w * 0.76f, h * 0.28f, w * 0.15f)
                drawSpire(w * 0.50f, h * 0.08f, w * 0.20f)
            }
        }
    }
}

@Composable
fun BearSeatAvatarIcon(isAi: Boolean, isHardAi: Boolean = false, size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val mainColor = when {
            !isAi -> Color(0xFFD99A4E)
            isHardAi -> Color(0xFFA78BFA)
            else -> Color(0xFF38BDF8)
        }
        // Upright oblong ears + pear-shaped chubby cheeks
        drawRoundRect(
            color = mainColor,
            topLeft = Offset(w * 0.22f, h * 0.06f),
            size = Size(w * 0.13f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        drawRoundRect(
            color = mainColor,
            topLeft = Offset(w * 0.65f, h * 0.06f),
            size = Size(w * 0.13f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        drawOval(color = mainColor, topLeft = Offset(w * 0.20f, h * 0.16f), size = Size(w * 0.60f, h * 0.50f))
        drawOval(color = mainColor, topLeft = Offset(w * 0.10f, h * 0.36f), size = Size(w * 0.80f, h * 0.56f))
        if (isAi) {
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(w * 0.24f, h * 0.32f),
                size = Size(w * 0.52f, h * 0.20f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            val eyeGlow = if (isHardAi) Color(0xFFFDE047) else Color(0xFF4ADE80)
            drawCircle(color = eyeGlow, radius = w * 0.055f, center = Offset(w * 0.39f, h * 0.42f))
            drawCircle(color = eyeGlow, radius = w * 0.055f, center = Offset(w * 0.61f, h * 0.42f))
            drawOval(color = Color(0xFF334155), topLeft = Offset(w * 0.36f, h * 0.53f), size = Size(w * 0.28f, h * 0.14f))
        } else {
            // Twin tall white eye patches + cross-eyed excited gaze + wide taupe muzzle & open grin
            drawOval(color = Color(0xFFFFFBEB), topLeft = Offset(w * 0.27f, h * 0.23f), size = Size(w * 0.21f, h * 0.27f))
            drawOval(color = Color(0xFFFFFBEB), topLeft = Offset(w * 0.52f, h * 0.23f), size = Size(w * 0.21f, h * 0.27f))
            drawCircle(color = Color(0xFF0F172A), radius = w * 0.05f, center = Offset(w * 0.41f, h * 0.39f))
            drawCircle(color = Color(0xFF0F172A), radius = w * 0.05f, center = Offset(w * 0.59f, h * 0.39f))
            drawOval(color = Color(0xFF9C8279), topLeft = Offset(w * 0.19f, h * 0.49f), size = Size(w * 0.62f, h * 0.40f))
            val grin = Path().apply {
                moveTo(w * 0.31f, h * 0.64f)
                lineTo(w * 0.69f, h * 0.64f)
                cubicTo(w * 0.67f, h * 0.83f, w * 0.33f, h * 0.83f, w * 0.31f, h * 0.64f)
                close()
            }
            drawPath(grin, Color(0xFF4C1D24))
            drawOval(color = Color(0xFF64748B), topLeft = Offset(w * 0.36f, h * 0.46f), size = Size(w * 0.28f, h * 0.14f))
        }
    }
}
