package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.AudioEffectsController
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary
import com.example.ui.theme.WarningAmber

/**
 * Studio-Grade Audio Equalizer & Sound Enhancement Dialog.
 * Supports:
 * - Presets (Flat, Bass Boost, Cinema, Vocal, Podcast, Pop, Rock, Jazz, Night)
 * - True vertical hardware EQ band sliders using device min/max dB range
 * - Volume Boost (LoudnessEnhancer up to +200%)
 * - Bass Boost & 3D Virtualizer / Surround
 */
@Composable
fun SoundEqualizerDialog(
    audioEffects: AudioEffectsController,
    onDismiss: () -> Unit
) {
    val bassBoostVal by audioEffects.bassBoostStrength.collectAsState()
    val virtualizerVal by audioEffects.virtualizerStrength.collectAsState()
    val loudnessVal by audioEffects.loudnessGainMb.collectAsState()
    val selectedPreset by audioEffects.selectedPreset.collectAsState()
    val bandLevels by audioEffects.bandLevels.collectAsState()

    val bands = remember(audioEffects.numberOfBands) {
        (0 until audioEffects.numberOfBands).map { it.toShort() }
    }
    val minLvl = audioEffects.minBandLevel.toFloat()
    val maxLvl = audioEffects.maxBandLevel.toFloat()
    val boostPercent = 100 + ((loudnessVal.toFloat() / AudioEffectsController.MAX_LOUDNESS_GAIN_MB.toFloat()) * 100f).toInt()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = ElegantDarkCard,
            border = BorderStroke(1.dp, ElegantLavender.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(ElegantDeepPlum, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Equalizer,
                                contentDescription = null,
                                tint = ElegantLavender,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Studio Equalizer & FX",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = ElegantTextPrimary
                                )
                            )
                            Text(
                                text = "Preset: $selectedPreset",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElegantLavender
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { audioEffects.resetAll() }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reset",
                                tint = ElegantTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", color = ElegantTextSecondary, fontSize = 12.sp)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = ElegantTextMuted)
                        }
                    }
                }

                // Preset Chips Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioEffectsController.PRESETS.forEach { preset ->
                        val isSelected = selectedPreset == preset.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { audioEffects.applyPreset(preset) },
                            label = {
                                Text(
                                    text = preset.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElegantLavender,
                                selectedLabelColor = ElegantDeepPlum,
                                containerColor = ElegantDarkSurface,
                                labelColor = ElegantTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = ElegantDarkBorder,
                                selectedBorderColor = ElegantLavender
                            )
                        )
                    }
                }

                // Vertical Hardware EQ Bands
                if (bands.isNotEmpty() && maxLvl > minLvl) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ElegantDarkSurface,
                        border = BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "FREQUENCY BANDS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = ElegantTextMuted,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                bands.forEachIndexed { idx, band ->
                                    val level = bandLevels.getOrNull(idx)?.toFloat() ?: 0f
                                    val dbValue = level / 100f
                                    val freqHz = audioEffects.getBandFreq(band)
                                    val freqLabel = if (freqHz >= 1000) {
                                        if (freqHz % 1000 == 0) "${freqHz / 1000}k" else String.format(java.util.Locale.US, "%.1fk", freqHz / 1000f)
                                    } else {
                                        "${freqHz}Hz"
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = String.format(java.util.Locale.US, "%+.0f", dbValue),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = if (kotlin.math.abs(dbValue) > 0.5f) AccentCyan else ElegantTextMuted,
                                            textAlign = TextAlign.Center
                                        )

                                        Slider(
                                            value = level.coerceIn(minLvl, maxLvl),
                                            onValueChange = {
                                                audioEffects.setBandLevel(band, it.toInt().toShort())
                                            },
                                            valueRange = minLvl..maxLvl,
                                            colors = SliderDefaults.colors(
                                                thumbColor = ElegantLavender,
                                                activeTrackColor = ElegantLavender,
                                                inactiveTrackColor = ElegantDarkBorder
                                            ),
                                            modifier = Modifier
                                                .graphicsLayer {
                                                    rotationZ = 270f
                                                    transformOrigin = TransformOrigin(0f, 0f)
                                                }
                                                .layout { measurable, constraints ->
                                                    val placeable = measurable.measure(
                                                        Constraints(
                                                            minWidth = constraints.minHeight,
                                                            maxWidth = constraints.maxHeight,
                                                            minHeight = constraints.minWidth,
                                                            maxHeight = constraints.maxWidth
                                                        )
                                                    )
                                                    layout(placeable.height, placeable.width) {
                                                        placeable.place(-placeable.width, 0)
                                                    }
                                                }
                                                .width(126.dp)
                                                .height(44.dp)
                                        )

                                        Text(
                                            text = freqLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = ElegantTextSecondary,
                                            maxLines = 1,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.6f))

                // Volume Boost (+200% LoudnessEnhancer)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.VolumeUp,
                                contentDescription = null,
                                tint = if (boostPercent > 150) WarningAmber else AccentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "Volume Boost",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                        }
                        Text(
                            "$boostPercent%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (boostPercent > 150) WarningAmber else AccentCyan
                        )
                    }
                    Slider(
                        value = loudnessVal.toFloat(),
                        onValueChange = { audioEffects.setLoudnessGainMb(it.toInt()) },
                        valueRange = 0f..AudioEffectsController.MAX_LOUDNESS_GAIN_MB.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = if (boostPercent > 150) WarningAmber else AccentCyan,
                            activeTrackColor = if (boostPercent > 150) WarningAmber else AccentCyan,
                            inactiveTrackColor = ElegantDarkBorder
                        )
                    )
                }

                // Bass Boost
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(18.dp))
                            Text(
                                "Bass Boost",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                        }
                        Text(
                            "${bassBoostVal / 10}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantLavender
                        )
                    }
                    Slider(
                        value = bassBoostVal.toFloat(),
                        onValueChange = { audioEffects.setBassBoostStrength(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElegantLavender,
                            activeTrackColor = ElegantLavender,
                            inactiveTrackColor = ElegantDarkBorder
                        )
                    )
                }

                // 3D Virtualizer / Surround
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(18.dp))
                            Text(
                                "3D Surround Sound",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ElegantTextPrimary
                            )
                        }
                        Text(
                            "${virtualizerVal / 10}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElegantLavender
                        )
                    }
                    Slider(
                        value = virtualizerVal.toFloat(),
                        onValueChange = { audioEffects.setVirtualizerStrength(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElegantLavender,
                            activeTrackColor = ElegantLavender,
                            inactiveTrackColor = ElegantDarkBorder
                        )
                    )
                }

                // Done Button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    )
                ) {
                    Text("Done", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
