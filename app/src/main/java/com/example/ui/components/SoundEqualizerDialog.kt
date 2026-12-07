package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.media.AudioEffectsController
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDeepPlum
import com.example.ui.theme.ElegantLavender
import com.example.ui.theme.ElegantTextMuted
import com.example.ui.theme.ElegantTextPrimary
import com.example.ui.theme.ElegantTextSecondary

/**
 * Modern Audio Equalizer & Sound Enhancement Dialog.
 * Supports: 5-Band Equalizer, Bass Boost slider, and Virtualizer/Surround Sound slider.
 */
@Composable
fun SoundEqualizerDialog(
    audioEffects: AudioEffectsController,
    onDismiss: () -> Unit
) {
    var bassBoostVal by remember { mutableFloatStateOf(300f) }
    var virtualizerVal by remember { mutableFloatStateOf(200f) }
    val bands = remember {
        (0 until audioEffects.numberOfBands).map { band ->
            band.toShort()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ElegantDarkCard,
            border = BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Equalizer,
                        contentDescription = null,
                        tint = ElegantLavender,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Sound & Equalizer FX",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = ElegantTextPrimary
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(16.dp))
                            Text("Bass Boost", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = ElegantTextPrimary)
                        }
                        Text("${(bassBoostVal / 10).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ElegantTextSecondary)
                    }
                    Slider(
                        value = bassBoostVal,
                        onValueChange = {
                            bassBoostVal = it
                            audioEffects.setBassBoostStrength(it.toInt())
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElegantLavender,
                            activeTrackColor = ElegantLavender,
                            inactiveTrackColor = ElegantDarkBorder
                        )
                    )
                }

                // Virtualizer / 3D Surround
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = ElegantLavender, modifier = Modifier.size(16.dp))
                            Text("3D Virtualizer / Surround", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = ElegantTextPrimary)
                        }
                        Text("${(virtualizerVal / 10).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ElegantTextSecondary)
                    }
                    Slider(
                        value = virtualizerVal,
                        onValueChange = {
                            virtualizerVal = it
                            audioEffects.setVirtualizerStrength(it.toInt())
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElegantLavender,
                            activeTrackColor = ElegantLavender,
                            inactiveTrackColor = ElegantDarkBorder
                        )
                    )
                }

                // Hardware Equalizer Bands (if available on device)
                if (bands.isNotEmpty()) {
                    Text(
                        text = "Frequency Equalizer",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElegantTextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        bands.forEach { band ->
                            var bandLevel by remember { mutableFloatStateOf(0f) }
                            val freqHz = audioEffects.getBandFreq(band)

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (freqHz >= 1000) "${freqHz / 1000}k" else "${freqHz}Hz",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    color = ElegantTextMuted
                                )
                                Slider(
                                    value = bandLevel,
                                    onValueChange = {
                                        bandLevel = it
                                        audioEffects.setBandLevel(band, it.toInt().toShort())
                                    },
                                    valueRange = -1000f..1000f,
                                    modifier = Modifier.height(100.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = ElegantLavender,
                                        activeTrackColor = ElegantLavender,
                                        inactiveTrackColor = ElegantDarkBorder
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Done Button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantLavender,
                        contentColor = ElegantDeepPlum
                    )
                ) {
                    Text("Apply & Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
