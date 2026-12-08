package com.notis.choir.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notis.choir.audio.PianoSynth

/** One octave from middle C (C4) to C5, as MIDI note numbers; the octave switch shifts them. */
private val WhiteKeys = listOf(60 to "Do", 62 to "Re", 64 to "Mi", 65 to "Fa", 67 to "Sol", 69 to "La", 71 to "Si", 72 to "Do")

/** Black keys and the white key they sit to the right of. */
private val BlackKeys = listOf(61 to 0, 63 to 1, 66 to 3, 68 to 4, 70 to 5)

/** Octave choices: the same keys sound one octave lower, as written, or one octave higher. */
private val Octaves = listOf(-1 to "Low", 0 to "Middle", 1 to "High")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PianoPanel(piano: PianoSynth, octave: Int, onOctaveChange: (Int) -> Unit, onClose: () -> Unit) {
    Surface(
        color = Color(0xFF2B2B2B),
        shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Take a tone", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(32.dp))
                SingleChoiceSegmentedButtonRow(Modifier.width(420.dp)) {
                    Octaves.forEachIndexed { i, (value, label) ->
                        SegmentedButton(
                            selected = octave == value,
                            onClick = { onOctaveChange(value) },
                            shape = SegmentedButtonDefaults.itemShape(i, Octaves.size),
                            modifier = Modifier.height(56.dp),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = Color(0xFF90CAF9),
                                activeContentColor = Color.Black,
                                inactiveContainerColor = Color(0xFF3A3A3A),
                                inactiveContentColor = Color.White,
                            ),
                            label = { Text(label, style = MaterialTheme.typography.titleMedium) },
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledIconButton(
                    onClick = onClose,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFD32F2F)),
                ) {
                    Icon(Icons.Default.Close, "Close piano", Modifier.size(48.dp), tint = Color.White)
                }
            }
            Spacer(Modifier.height(12.dp))
            PianoKeyboard(piano, octave * 12, Modifier.fillMaxWidth().height(280.dp))
        }
    }
}

@Composable
private fun PianoKeyboard(piano: PianoSynth, shift: Int, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(8.dp))) {
        val whiteW = maxWidth / WhiteKeys.size
        Row(Modifier.fillMaxSize()) {
            WhiteKeys.forEach { (note, label) ->
                PianoKey(piano, note + shift, label, black = false, modifier = Modifier.width(whiteW).fillMaxHeight())
            }
        }
        BlackKeys.forEach { (note, afterWhite) ->
            val blackW: Dp = whiteW * 0.6f
            PianoKey(
                piano, note + shift, null, black = true,
                modifier = Modifier
                    .offset(x = whiteW * (afterWhite + 1) - blackW / 2)
                    .width(blackW)
                    .fillMaxHeight(0.6f),
            )
        }
    }
}

@Composable
private fun PianoKey(piano: PianoSynth, note: Int, label: String?, black: Boolean, modifier: Modifier) {
    var pressed by remember { mutableStateOf(false) }
    val color = when {
        pressed -> Color(0xFF90CAF9)
        black -> Color(0xFF111111)
        else -> Color.White
    }
    Box(
        modifier
            .border(1.dp, Color(0xFF555555), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
            .background(color, RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
            .pointerInput(note) {
                detectTapGestures(onPress = {
                    pressed = true
                    piano.play(note)
                    tryAwaitRelease()
                    pressed = false
                })
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (label != null) {
            Text(label, fontSize = 28.sp, fontWeight = FontWeight.Medium, color = Color(0xFF444444), modifier = Modifier.padding(bottom = 16.dp))
        }
    }
}
