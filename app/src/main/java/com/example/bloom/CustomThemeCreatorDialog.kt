package com.example.bloom

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun CustomThemeCreatorDialog(
    initialPalette: ThemePalette,
    isCreatingNew: Boolean,
    onDismiss: () -> Unit,
    onSavePalette: (ThemePalette) -> Unit
) {
    var draftPalette by remember(initialPalette.id) { mutableStateOf(initialPalette) }
    var nameInput by remember(initialPalette.id) { mutableStateOf(initialPalette.name) }
    var selectedSlot by remember { mutableStateOf(CustomColorSlot.BG) }

    val activeSlotColor = when (selectedSlot) {
        CustomColorSlot.BG -> draftPalette.background
        CustomColorSlot.SURFACE -> draftPalette.surface
        CustomColorSlot.MUSCLE -> draftPalette.muscleColor
        CustomColorSlot.WORKOUT -> draftPalette.workoutColor
        CustomColorSlot.KCAL -> draftPalette.kcalColor
        CustomColorSlot.PROT -> draftPalette.protColor
        CustomColorSlot.CARBS -> draftPalette.carbsColor
        CustomColorSlot.FAT -> draftPalette.fatColor
        CustomColorSlot.SURFACE_LIGHT -> draftPalette.surfaceLight
        CustomColorSlot.BORDER -> draftPalette.border
    }

    val initialHsv = remember(selectedSlot) { colorToHsvArray(activeSlotColor) }
    var hue by remember(selectedSlot) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(selectedSlot) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(selectedSlot) { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(selectedSlot) { mutableStateOf(colorToHexString(activeSlotColor)) }

    fun updateDraftSlotColor(newColor: Color, updateHexField: Boolean = true) {
        if (updateHexField) {
            hexInput = colorToHexString(newColor)
        }
        draftPalette = when (selectedSlot) {
            CustomColorSlot.BG -> draftPalette.copy(background = newColor)
            CustomColorSlot.SURFACE -> {
                val autoSurfaceLight = Color(
                    red = (newColor.red + 0.05f).coerceIn(0f, 1f),
                    green = (newColor.green + 0.05f).coerceIn(0f, 1f),
                    blue = (newColor.blue + 0.06f).coerceIn(0f, 1f),
                    alpha = 1f
                )
                val autoBorder = Color(
                    red = (newColor.red + 0.11f).coerceIn(0f, 1f),
                    green = (newColor.green + 0.11f).coerceIn(0f, 1f),
                    blue = (newColor.blue + 0.13f).coerceIn(0f, 1f),
                    alpha = 1f
                )
                draftPalette.copy(surface = newColor, surfaceLight = autoSurfaceLight, border = autoBorder)
            }
            CustomColorSlot.MUSCLE -> draftPalette.copy(muscleColor = newColor)
            CustomColorSlot.WORKOUT -> draftPalette.copy(workoutColor = newColor)
            CustomColorSlot.KCAL -> draftPalette.copy(kcalColor = newColor)
            CustomColorSlot.PROT -> draftPalette.copy(protColor = newColor)
            CustomColorSlot.CARBS -> draftPalette.copy(carbsColor = newColor)
            CustomColorSlot.FAT -> draftPalette.copy(fatColor = newColor)
            CustomColorSlot.SURFACE_LIGHT -> draftPalette.copy(surfaceLight = newColor)
            CustomColorSlot.BORDER -> draftPalette.copy(border = newColor)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(draftPalette.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(draftPalette.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Annuler",
                    color = draftPalette.kcalColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onDismiss() }
                )
                Text(
                    text = if (isCreatingNew) "Créer un thème" else "Modifier le thème",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = {
                        onSavePalette(
                            draftPalette.copy(
                                name = nameInput.trim().ifBlank { "Mon Style" },
                                isCustom = true
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = draftPalette.kcalColor),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Enregistrer", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(draftPalette.surface)
                            .border(1.dp, draftPalette.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Titre du style :",
                            color = AppColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            textStyle = TextStyle(fontFamily = BloomFontFamily, 
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(draftPalette.kcalColor),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(draftPalette.surface)
                            .border(1.5.dp, draftPalette.border, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "APERÇU EN DIRECT",
                                color = draftPalette.kcalColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = "Clique sur un élément pour le modifier",
                                color = AppColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PreviewMiniChip(
                                        label = "Kcal",
                                        color = draftPalette.kcalColor,
                                        bg = draftPalette.surfaceLight,
                                        isFocused = selectedSlot == CustomColorSlot.KCAL,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedSlot = CustomColorSlot.KCAL }
                                    )
                                    PreviewMiniChip(
                                        label = "Prot",
                                        color = draftPalette.protColor,
                                        bg = draftPalette.surfaceLight,
                                        isFocused = selectedSlot == CustomColorSlot.PROT,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedSlot = CustomColorSlot.PROT }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PreviewMiniChip(
                                        label = "Gluc",
                                        color = draftPalette.carbsColor,
                                        bg = draftPalette.surfaceLight,
                                        isFocused = selectedSlot == CustomColorSlot.CARBS,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedSlot = CustomColorSlot.CARBS }
                                    )
                                    PreviewMiniChip(
                                        label = "Lip",
                                        color = draftPalette.fatColor,
                                        bg = draftPalette.surfaceLight,
                                        isFocused = selectedSlot == CustomColorSlot.FAT,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedSlot = CustomColorSlot.FAT }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(draftPalette.surface)
                            .border(1.dp, draftPalette.border, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CustomColorSlot.entries.filter { it != CustomColorSlot.MUSCLE && it != CustomColorSlot.WORKOUT }) { slot ->
                                val isSlotSelected = selectedSlot == slot
                                val slotColor = when (slot) {
                                    CustomColorSlot.BG -> draftPalette.background
                                    CustomColorSlot.SURFACE -> draftPalette.surface
                                    CustomColorSlot.MUSCLE -> draftPalette.muscleColor
                                    CustomColorSlot.WORKOUT -> draftPalette.workoutColor
                                    CustomColorSlot.KCAL -> draftPalette.kcalColor
                                    CustomColorSlot.PROT -> draftPalette.protColor
                                    CustomColorSlot.CARBS -> draftPalette.carbsColor
                                    CustomColorSlot.FAT -> draftPalette.fatColor
                                    CustomColorSlot.SURFACE_LIGHT -> draftPalette.surfaceLight
                                    CustomColorSlot.BORDER -> draftPalette.border
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSlotSelected) draftPalette.surfaceLight else draftPalette.background)
                                        .border(
                                            width = if (isSlotSelected) 1.5.dp else 1.dp,
                                            color = if (isSlotSelected) Color.White else draftPalette.border,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { selectedSlot = slot }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(slotColor)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Text(
                                        text = slot.label,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSlotSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        val pureHueColor = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, draftPalette.border, RoundedCornerShape(14.dp))
                                .pointerInput(selectedSlot) {
                                    detectTapGestures { offset ->
                                        sat = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        value = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        updateDraftSlotColor(Color.hsv(hue, sat, value))
                                    }
                                }
                                .pointerInput(selectedSlot) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        sat = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        value = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        updateDraftSlotColor(Color.hsv(hue, sat, value))
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.White, pureHueColor)
                                    )
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black)
                                    )
                                )

                                val cx = sat * size.width
                                val cy = (1f - value) * size.height
                                drawCircle(
                                    color = Color.Black,
                                    radius = 9.dp.toPx(),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 2.5.dp.toPx())
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 7.dp.toPx(),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }

                        val rainbowColors = remember {
                            listOf(
                                Color.hsv(0f, 1f, 1f),
                                Color.hsv(60f, 1f, 1f),
                                Color.hsv(120f, 1f, 1f),
                                Color.hsv(180f, 1f, 1f),
                                Color.hsv(240f, 1f, 1f),
                                Color.hsv(300f, 1f, 1f),
                                Color.hsv(360f, 1f, 1f)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .border(1.dp, draftPalette.border, RoundedCornerShape(13.dp))
                                .pointerInput(selectedSlot) {
                                    detectTapGestures { offset ->
                                        hue = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                                        updateDraftSlotColor(Color.hsv(hue, sat, value))
                                    }
                                }
                                .pointerInput(selectedSlot) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        hue = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                                        updateDraftSlotColor(Color.hsv(hue, sat, value))
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(brush = Brush.horizontalGradient(rainbowColors))
                                val thumbX = (hue / 360f).coerceIn(0f, 1f) * size.width
                                drawCircle(
                                    color = Color.Black,
                                    radius = 10.dp.toPx(),
                                    center = Offset(thumbX, size.height / 2f),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 8.dp.toPx(),
                                    center = Offset(thumbX, size.height / 2f),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(activeSlotColor)
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            )

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(draftPalette.surfaceLight)
                                    .border(1.dp, draftPalette.border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "HEX",
                                    color = AppColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                BasicTextField(
                                    value = hexInput,
                                    onValueChange = { raw ->
                                        val cleaned = "#" + raw.uppercase()
                                            .filter { it in '0'..'9' || it in 'A'..'F' }
                                            .take(6)
                                        hexInput = cleaned
                                        parseHexToColorOrNull(cleaned)?.let { parsedColor ->
                                            val hsv = colorToHsvArray(parsedColor)
                                            hue = hsv[0]
                                            sat = hsv[1]
                                            value = hsv[2]
                                            updateDraftSlotColor(parsedColor, updateHexField = false)
                                        }
                                    },
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    singleLine = true,
                                    cursorBrush = SolidColor(draftPalette.kcalColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewMiniChip(
    label: String,
    color: Color,
    bg: Color,
    isFocused: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) color else color.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}
