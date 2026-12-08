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
import androidx.compose.material3.MaterialTheme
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

/** One octave, C4 (middle C) to C5, as MIDI note numbers. */
private val WhiteKeys = listOf(60 to "Do", 62 to "Re", 64 to "Mi", 65 to "Fa", 67 to "Sol", 69 to "La", 71 to "Si", 72 to "Do")

/** Black keys and the white key they sit to the right of. */
private val BlackKeys = listOf(61 to 0, 63 to 1, 66 to 3, 68 to 4, 70 to 5)

@Composable
fun PianoPanel(onKey: (Int) -> Unit, onClose: () -> Unit) {
    Surface(
        color = Color(0xFF2B2B2B),
        shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Take a tone", color = Color.White, style = MaterialTheme.typography.titleLarge)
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
            PianoKeyboard(onKey, Modifier.fillMaxWidth().height(280.dp))
        }
    }
}

@Composable
private fun PianoKeyboard(onKey: (Int) -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(8.dp))) {
        val whiteW = maxWidth / WhiteKeys.size
        Row(Modifier.fillMaxSize()) {
            WhiteKeys.forEach { (note, label) ->
                PianoKey(note, label, onKey, black = false, modifier = Modifier.width(whiteW).fillMaxHeight())
            }
        }
        BlackKeys.forEach { (note, afterWhite) ->
            val blackW: Dp = whiteW * 0.6f
            PianoKey(
                note, null, onKey, black = true,
                modifier = Modifier
                    .offset(x = whiteW * (afterWhite + 1) - blackW / 2)
                    .width(blackW)
                    .fillMaxHeight(0.6f),
            )
        }
    }
}

@Composable
private fun PianoKey(note: Int, label: String?, onKey: (Int) -> Unit, black: Boolean, modifier: Modifier) {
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
                    onKey(note)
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
