package io.github.scooper4711.fieldguide.ui.skin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.scooper4711.fieldguide.skins.SkinSlot

/**
 * The entry's name on its plate (Starship) or on the panel (Parchment), and its level on a pennant or a hexagon,
 * over a painted page, which hides its own heading: Field Guide's `EntryHeading`.
 */
@Composable
fun EntryHeading(name: String, level: Int?, skin: Skin) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // The name takes the room the level leaves, and its plate only as much as its words: the level stays at
        // the panel's edge.
        Box(Modifier.weight(1f).padding(end = 14.dp)) { HeadingName(name, skin) }
        if (level != null) SkinLevel(level, skin)
    }
}

@Composable
private fun HeadingName(name: String, skin: Skin) {
    val text = @Composable {
        Text(
            name.uppercase(), maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
            modifier = Modifier.semantics { heading() },
        )
    }
    val plate = skin.face(SkinSlot.HEADING)
    if (plate == null) {
        Box(Modifier.padding(vertical = 6.dp)) { text() }
    } else {
        Box(Modifier.skinFace(plate, skin.pictures).padding(horizontal = 16.dp, vertical = 6.dp)) {
            SkinInked(plate, text)
        }
    }
}

/** A level on its face, read by TalkBack as "Level 3": the kit's `SkinLevel`. */
@Composable
private fun SkinLevel(level: Int, skin: Skin) {
    val face = skin.face(SkinSlot.LEVEL) ?: return
    Box(
        Modifier.size(64.dp, 74.dp).skinFace(face, skin.pictures)
            .clearAndSetSemantics { contentDescription = "Level $level" },
        contentAlignment = Alignment.Center,
    ) {
        SkinInked(face) {
            Column(
                Modifier.padding(bottom = (face.contentOffset * 2).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-2).dp),
            ) {
                Text("LEVEL", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = face.ink.secondary.color)
                Text("$level", fontSize = 28.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
        }
    }
}
