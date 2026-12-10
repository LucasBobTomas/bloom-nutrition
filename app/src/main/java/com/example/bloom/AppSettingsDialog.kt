package com.example.bloom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

// =========================================================================
// 10. FENÊTRE "PARAMÈTRES" + SAUVEGARDE PC & CORBEILLE DISCRÈTE
// =========================================================================

internal enum class CustomColorSlot(val label: String) {
    BG("Fond"),
    SURFACE("Cartes"),
    MUSCLE("Muscles (Corps)"),
    WORKOUT("Muscu (UI)"),
    KCAL("Calories"),
    PROT("Protéines"),
    CARBS("Glucides"),
    FAT("Lipides"),
    SURFACE_LIGHT("Sous-cartes"),
    BORDER("Bordures")
}

internal fun colorToHexString(color: Color): String {
    val argb = color.toArgb()
    return String.format("#%06X", 0xFFFFFF and argb)
}

internal fun parseHexToColorOrNull(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return Color(0xFF000000.toInt() or rgb)
}

internal fun colorToHsvArray(color: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv
}

@Composable
fun AppGlobalSettingsDialog(
    nutritionSettings: NutritionSettingsState,
    onSaveNutritionSettings: (NutritionSettingsState) -> Unit,
    currentThemeIndex: Int,
    onSelectTheme: (Int) -> Unit,
    onReloadAllFromStorage: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val safeThemeIndex = currentThemeIndex.coerceIn(0, AvailableThemes.lastIndex)

    var editingThemeIndex by remember { mutableStateOf(null as Int?) }
    var themeIndexPendingDeletion by remember { mutableStateOf(null as Int?) }

    // États discrets : corbeille des séances récentes & sauvegarde PC
    var backupCopiedFeedback by remember { mutableStateOf(false) }
    var showImportBackupDialog by remember { mutableStateOf(false) }
    var importSuccessFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(backupCopiedFeedback) {
        if (backupCopiedFeedback) {
            delay(2500L)
            backupCopiedFeedback = false
        }
    }

    LaunchedEffect(importSuccessFeedback) {
        if (importSuccessFeedback) {
            delay(2500L)
            importSuccessFeedback = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.Background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = AppColors.TextPrimary)
                }
                Text(
                    text = "Paramètres",
                    color = AppColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    NutritionProfileSection(
                        currentSettings = nutritionSettings,
                        onSaveSettings = onSaveNutritionSettings
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(AppColors.Surface)
                            .border(1.dp, AppColors.Border, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Thème",
                                color = AppColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppColors.KcalGreen)
                                    .clickable { editingThemeIndex = -1 }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "+ Créer un thème",
                                    color = Color.Black,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        // Tous les thèmes prédéfinis d'abord, les thèmes perso à la fin (la position enregistrée ne change pas)
                        AvailableThemes.withIndex().sortedBy { it.value.isCustom }.forEach { (idx, theme) ->
                            val isSelected = safeThemeIndex == idx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(theme.background)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) theme.kcalColor else theme.border,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectTheme(idx) }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(theme.surface)
                                            .border(1.dp, theme.border, RoundedCornerShape(5.dp))
                                    )
                                    Text(
                                        text = theme.name,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isSelected) {
                                        Text(
                                            text = "✓",
                                            color = theme.kcalColor,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        theme.kcalColor,
                                        theme.protColor,
                                        theme.carbsColor,
                                        theme.fatColor,
                                        theme.muscleColor
                                    ).forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(13.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                    }

                                    if (theme.isCustom) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Modifier thème",
                                            tint = AppColors.TextSecondary,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { editingThemeIndex = idx }
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Supprimer thème",
                                            tint = AppColors.DangerRed,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { themeIndexPendingDeletion = idx }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION DISCRÈTE : SAUVEGARDE PC
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(AppColors.Surface.copy(alpha = 0.7f))
                            .border(1.dp, AppColors.Border.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "SAUVEGARDE & RÉCUPÉRATION",
                            color = AppColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (backupCopiedFeedback) AppColors.KcalGreen.copy(alpha = 0.18f)
                                        else AppColors.SurfaceLight
                                    )
                                    .border(
                                        1.dp,
                                        if (backupCopiedFeedback) AppColors.KcalGreen else AppColors.Border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        val json = AppStorageManager.exportFullBackupJson(context)
                                        clipboardManager.setText(AnnotatedString(json))
                                        backupCopiedFeedback = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (backupCopiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = if (backupCopiedFeedback) AppColors.KcalGreen else AppColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (backupCopiedFeedback) "Copié !" else "Exporter PC",
                                    color = if (backupCopiedFeedback) AppColors.KcalGreen else AppColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (importSuccessFeedback) AppColors.KcalGreen.copy(alpha = 0.18f)
                                        else AppColors.SurfaceLight
                                    )
                                    .border(
                                        1.dp,
                                        if (importSuccessFeedback) AppColors.KcalGreen else AppColors.Border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { showImportBackupDialog = true }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (importSuccessFeedback) Icons.Default.Check else Icons.Default.ContentPaste,
                                    contentDescription = null,
                                    tint = if (importSuccessFeedback) AppColors.KcalGreen else AppColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (importSuccessFeedback) "Restauré !" else "Importer PC",
                                    color = if (importSuccessFeedback) AppColors.KcalGreen else AppColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                    }
                }
            }
        }
    }

    if (showImportBackupDialog) {
        var jsonInput by remember { mutableStateOf("") }
        var importError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showImportBackupDialog = false },
            containerColor = AppColors.Surface,
            title = {
                Text(
                    text = "Importer une sauvegarde PC",
                    color = AppColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Colle le JSON exporté depuis Bloom :",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.SurfaceLight)
                                .clickable {
                                    val clip = clipboardManager.getText()?.text ?: ""
                                    if (clip.isNotBlank()) {
                                        jsonInput = clip
                                        importError = false
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = AppColors.KcalGreen, modifier = Modifier.size(13.dp))
                            Text("Coller", color = AppColors.KcalGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (importError) {
                        Text(
                            text = "Format JSON invalide ou vide.",
                            color = AppColors.DangerRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppColors.Background)
                            .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        if (jsonInput.isEmpty()) {
                            Text(
                                text = "{ \"app\": \"Bloom\", ... }",
                                color = AppColors.TextSecondary.copy(alpha = 0.45f),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        BasicTextField(
                            value = jsonInput,
                            onValueChange = {
                                jsonInput = it
                                importError = false
                            },
                            textStyle = TextStyle(
                                color = AppColors.TextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            ),
                            cursorBrush = SolidColor(AppColors.KcalGreen),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = AppStorageManager.importFullBackupJson(context, jsonInput)
                        if (ok) {
                            onReloadAllFromStorage()
                            importSuccessFeedback = true
                            showImportBackupDialog = false
                        } else {
                            importError = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen)
                ) {
                    Text("Importer", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportBackupDialog = false }) {
                    Text("Annuler", color = AppColors.TextSecondary)
                }
            }
        )
    }

    themeIndexPendingDeletion?.let { idxToDelete ->
        val targetTheme = AvailableThemes.getOrNull(idxToDelete)
        if (targetTheme != null) {
            AlertDialog(
                onDismissRequest = { themeIndexPendingDeletion = null },
                containerColor = AppColors.Surface,
                title = {
                    Text(
                        text = "Supprimer ce thème ?",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Voulez-vous vraiment supprimer le thème « ${targetTheme.name} » ?",
                        color = AppColors.TextSecondary,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val fallbackIdx = CustomThemeStorage.deleteCustomThemeAt(context, idxToDelete)
                            onSelectTheme(fallbackIdx)
                            themeIndexPendingDeletion = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.DangerRed)
                    ) {
                        Text("Supprimer", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { themeIndexPendingDeletion = null }) {
                        Text("Annuler", color = AppColors.TextSecondary)
                    }
                }
            )
        }
    }

    editingThemeIndex?.let { targetIdx ->
        val isCreatingNew = targetIdx == -1
        val seedPalette = if (isCreatingNew) {
            val count = AvailableThemes.count { it.isCustom } + 1
            AvailableThemes[safeThemeIndex].copy(
                id = "custom_${UUID.randomUUID()}",
                name = "Style Perso $count",
                isCustom = true
            )
        } else {
            AvailableThemes.getOrElse(targetIdx) { AvailableThemes.first() }
        }

        CustomThemeCreatorDialog(
            initialPalette = seedPalette,
            isCreatingNew = isCreatingNew,
            onDismiss = { editingThemeIndex = null },
            onSavePalette = { finalPalette ->
                if (isCreatingNew) {
                    val createdIdx = CustomThemeStorage.createNewCustomTheme(context, finalPalette)
                    CustomThemeStorage.updateThemeAt(context, createdIdx, finalPalette)
                    onSelectTheme(createdIdx)
                } else {
                    CustomThemeStorage.updateThemeAt(context, targetIdx, finalPalette)
                    onSelectTheme(targetIdx)
                }
                editingThemeIndex = null
            }
        )
    }
}
