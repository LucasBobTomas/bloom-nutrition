package com.example.bloom

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.pow

@Composable
fun DomeBottomNavigation(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    continuousPagePosition: Float? = null
) {
    val pillShape = RoundedCornerShape(30.dp)
    val tabs = remember { listOf(MainTab.NUTRITION, MainTab.GRAPHE) }
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    fun colorForIndex(index: Int): Color = when (index.coerceIn(0, 1)) {
        0 -> AppColors.KcalGreen
        else -> AppColors.CarbsBlue
    }

    var startIndex by remember { mutableIntStateOf(selectedIndex) }
    LaunchedEffect(selectedIndex) {
        startIndex = selectedIndex
    }

    val rawTarget = (continuousPagePosition ?: selectedIndex.toFloat()).coerceIn(0f, 1f)

    // Goutte principale : part vite et rebondit sur la cible
    val headPos by animateFloatAsState(
        targetValue = rawTarget,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = 420f
        ),
        label = "metaballHead"
    )

    // Goutte d'ancrage : retient au début puis lâche d'un coup
    val tailPos by animateFloatAsState(
        targetValue = rawTarget,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 140f
        ),
        label = "metaballTail"
    )

    val activeColor by animateColorAsState(
        targetValue = colorForIndex(selectedIndex),
        animationSpec = tween(durationMillis = 220),
        label = "metaballColor"
    )

    // Filtre Metaball matériel (Android 12+) : fusionne les cercles proches et coupe net quand ils s'éloignent
    val gooeyRenderEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blur = RenderEffect.createBlurEffect(22f, 22f, Shader.TileMode.DECAL)
            val alphaThresholdMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f, 0f,
                    0f, 0f, 0f, 38f, -1900f
                )
            )
            val threshold = RenderEffect.createColorFilterEffect(
                ColorMatrixColorFilter(alphaThresholdMatrix),
                blur
            )
            threshold.asComposeRenderEffect()
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 84.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = pillShape,
                    ambientColor = Color.Black,
                    spotColor = Color.Black
                )
                .clip(pillShape)
                .background(AppColors.DomeBg.copy(alpha = 0.96f))
                .border(width = 1.dp, color = AppColors.Border, shape = pillShape)
        ) {
            // Calque Metaball
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        renderEffect = gooeyRenderEffect
                        alpha = 0.26f
                    }
            ) {
                val slotW = size.width / 2f
                val cy = size.height / 2f
                val baseR = 20.5.dp.toPx()

                val xHead = slotW * headPos + slotW / 2f
                val xTail = slotW * tailPos + slotW / 2f
                val dist = abs(xHead - xTail)
                val normDist = (dist / slotW).coerceIn(0f, 1.5f)

                // La goutte arrière rétrécit au fur et à mesure qu'elle s'étire avant de claquer
                val tailR = (baseR * (1f - normDist * 0.55f)).coerceAtLeast(0f)
                val headR = baseR * (1f - (normDist * 0.12f).coerceIn(0f, 0.18f))

                if (tailR > 2f && dist < slotW * 0.95f) {
                    drawCircle(
                        color = activeColor,
                        radius = tailR,
                        center = Offset(xTail, cy)
                    )
                    // Goutte intermédiaire de tension qui casse dès que normDist > 0.65
                    val bridgeR = (baseR * 0.52f * (1f - (normDist / 0.68f).pow(1.6f))).coerceAtLeast(0f)
                    if (bridgeR > 1f) {
                        drawCircle(
                            color = activeColor,
                            radius = bridgeR,
                            center = Offset((xHead + xTail) * 0.5f, cy)
                        )
                    }
                }

                drawCircle(
                    color = activeColor,
                    radius = headR,
                    center = Offset(xHead, cy)
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingNavPillItem(
                    title = "Nutrition",
                    isSelected = selectedTab == MainTab.NUTRITION,
                    activeColor = AppColors.KcalGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(MainTab.NUTRITION) }
                ) { color -> DetailedBroccoliIcon(color) }

                FloatingNavPillItem(
                    title = "Graphes",
                    isSelected = selectedTab == MainTab.GRAPHE,
                    activeColor = AppColors.CarbsBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(MainTab.GRAPHE) }
                ) { color -> DetailedGraphIcon(color) }
            }
        }
    }
}

@Composable
private fun FloatingNavPillItem(
    title: String,
    isSelected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else AppColors.TextSecondary,
        animationSpec = tween(durationMillis = 200),
        label = "pillContentColor"
    )

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pillIconScale"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon(contentColor)
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = title,
            color = contentColor,
            fontSize = 8.5.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun DetailedBroccoliIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        val appleBody = Path().apply {
            moveTo(w * 0.50f, h * 0.34f)
            cubicTo(w * 0.34f, h * 0.25f, w * 0.14f, h * 0.36f, w * 0.16f, h * 0.58f)
            cubicTo(w * 0.18f, h * 0.78f, w * 0.34f, h * 0.92f, w * 0.44f, h * 0.89f)
            cubicTo(w * 0.48f, h * 0.87f, w * 0.52f, h * 0.87f, w * 0.56f, h * 0.89f)
            cubicTo(w * 0.66f, h * 0.92f, w * 0.82f, h * 0.78f, w * 0.84f, h * 0.58f)
            cubicTo(w * 0.86f, h * 0.36f, w * 0.66f, h * 0.25f, w * 0.50f, h * 0.34f)
            close()
        }
        drawPath(path = appleBody, color = color.copy(alpha = 0.16f))
        drawPath(path = appleBody, color = color, style = stroke)

        val stemPath = Path().apply {
            moveTo(w * 0.50f, h * 0.33f)
            cubicTo(w * 0.49f, h * 0.22f, w * 0.44f, h * 0.15f, w * 0.40f, h * 0.12f)
        }
        drawPath(path = stemPath, color = color, style = stroke)

        val leafPath = Path().apply {
            moveTo(w * 0.51f, h * 0.28f)
            cubicTo(w * 0.55f, h * 0.13f, w * 0.72f, h * 0.10f, w * 0.77f, h * 0.14f)
            cubicTo(w * 0.74f, h * 0.26f, w * 0.61f, h * 0.30f, w * 0.51f, h * 0.28f)
            close()
        }
        drawPath(path = leafPath, color = color)
    }
}

@Composable
fun DetailedGraphIcon(color: Color) {
    Canvas(modifier = Modifier.size(19.dp)) {
        val w = size.width
        val h = size.height
        val barW = w * 0.17f
        val radius = CornerRadius(2.dp.toPx())

        drawRoundRect(color = color.copy(alpha = 0.38f), topLeft = Offset(w * 0.14f, h * 0.58f), size = Size(barW, h * 0.30f), cornerRadius = radius)
        drawRoundRect(color = color.copy(alpha = 0.62f), topLeft = Offset(w * 0.42f, h * 0.42f), size = Size(barW, h * 0.46f), cornerRadius = radius)
        drawRoundRect(color = color, topLeft = Offset(w * 0.70f, h * 0.24f), size = Size(barW, h * 0.64f), cornerRadius = radius)

        val trendPath = Path().apply {
            moveTo(w * 0.16f, h * 0.44f)
            lineTo(w * 0.46f, h * 0.26f)
            lineTo(w * 0.78f, h * 0.12f)
        }
        drawPath(path = trendPath, color = color, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color = color, radius = 2.dp.toPx(), center = Offset(w * 0.78f, h * 0.12f))
    }
}