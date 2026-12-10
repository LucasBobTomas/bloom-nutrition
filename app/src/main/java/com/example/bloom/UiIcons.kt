package com.example.bloom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Icônes de l'app, au même style (Material), à la place des émojis.
 * Tout est regroupé ici : pour changer une icône partout, il suffit de la changer dans ce fichier.
 */

@Composable
private fun Glyph(icon: ImageVector, tint: Color, size: Dp, contentDescription: String?) {
    Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun SettingsGlyph(tint: Color = AppColors.TextPrimary, size: Dp = 20.dp) =
    Glyph(Icons.Outlined.Settings, tint, size, "Réglages")

@Composable
fun HistoryGlyph(tint: Color = AppColors.TextPrimary, size: Dp = 20.dp) =
    Glyph(Icons.Outlined.History, tint, size, "Historique")

@Composable
fun TimerGlyph(tint: Color = AppColors.CarbsBlue, size: Dp = 16.dp) =
    Glyph(Icons.Outlined.Timer, tint, size, "Chronomètre")

@Composable
fun BoltGlyph(tint: Color = AppColors.ProtOrange, size: Dp = 20.dp) =
    Glyph(Icons.Filled.Bolt, tint, size, null)

@Composable
fun LockGlyph(tint: Color = AppColors.TextSecondary, size: Dp = 14.dp) =
    Glyph(Icons.Outlined.Lock, tint, size, "Verrouillé")

@Composable
fun TrophyGlyph(tint: Color = AppColors.ProtOrange, size: Dp = 22.dp) =
    Glyph(Icons.Filled.EmojiEvents, tint, size, null)

@Composable
fun CameraGlyph(tint: Color = AppColors.TextSecondary, size: Dp = 24.dp) =
    Glyph(Icons.Outlined.PhotoCamera, tint, size, null)

enum class StatKind { DURATION, VOLUME, SETS, XP }

/** Petite stat avec icône : "[icône] 45 min". */
@Composable
fun IconStat(kind: StatKind, text: String, color: Color, fontSize: TextUnit = 12.sp, fontWeight: FontWeight = FontWeight.SemiBold) {
    val icon = when (kind) {
        StatKind.DURATION -> Icons.Outlined.Timer
        StatKind.VOLUME -> Icons.Outlined.FitnessCenter
        StatKind.SETS -> Icons.Outlined.Repeat
        StatKind.XP -> Icons.Filled.Bolt
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Glyph(icon, color, 14.dp, null)
        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight)
    }
}
