package io.github.scooper4711.fieldguide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.scooper4711.fieldguide.R
import io.github.scooper4711.fieldguide.browser.Peek
import io.github.scooper4711.fieldguide.browser.PeekPlacement
import io.github.scooper4711.fieldguide.skins.PageColors
import io.github.scooper4711.tabletopkit.skins.SkinSlot
import io.github.scooper4711.tabletopkit.skins.compose.LocalSkin
import io.github.scooper4711.tabletopkit.skins.compose.SkinInked
import io.github.scooper4711.tabletopkit.skins.compose.color
import io.github.scooper4711.tabletopkit.skins.compose.skinFace

/** The most a link's popover measures, as on the iPad. */
private val peekWidth = 460.dp
private val peekHeight = 560.dp

/** How far a popover keeps from the place tapped, so the link stays readable, and from the window's edges. */
private val peekGap = 16.dp

/**
 * A linked page in a popover beside the place its link was tapped, as tall as its page up to a limit. A tap
 * outside it or Back closes it.
 */
@Composable
fun PeekPopover(peek: Peek, model: ScreenModel) {
    val placement = placement(peek.place, LocalWindowInfo.current.containerSize, LocalDensity.current)
    val position = remember(placement) { PeekPosition(placement) }
    Popup(position, onDismissRequest = model.browser::closePeek, properties = PopupProperties(focusable = true)) {
        val size = with(LocalDensity.current) { placement.size.width.toDp() to placement.size.height.toDp() }
        val face = LocalSkin.current.face(SkinSlot.POPOVER)
        Surface(Modifier.widthIn(max = size.first).heightIn(max = size.second), shape = MaterialTheme.shapes.large,
                color = face?.ground?.color ?: MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp, shadowElevation = 8.dp) {
            PeekPage(peek, model)
        }
    }
}

/** A linked page in a sheet from the foot of the screen, where a popover has no room: on a phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeekSheet(peek: Peek, model: ScreenModel) {
    // The page scrolls by itself, so a drag inside the sheet mustn't move the sheet: it opens whole, and a tap
    // above it or Back closes it.
    val whole = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val face = LocalSkin.current.face(SkinSlot.POPOVER)
    ModalBottomSheet(
        onDismissRequest = model.browser::closePeek,
        sheetState = whole,
        containerColor = face?.ground?.color ?: BottomSheetDefaults.ContainerColor,
        sheetGesturesEnabled = false,
        dragHandle = null,
    ) {
        PeekPage(peek, model)
    }
}

/**
 * The page, under a bar with Open for an entry; painted, on the popover's face, whose edge stays the system's. A
 * trait's description has no page to open, so its bar closes it.
 */
@Composable
private fun PeekPage(peek: Peek, model: ScreenModel) {
    val skin = LocalSkin.current
    val face = skin.face(SkinSlot.POPOVER)
    if (face == null) {
        PeekColumn(peek, model, PageContent(peek.html, peek.anchor))
    } else {
        Box(Modifier.skinFace(face, skin.pictures)) {
            SkinInked(face) {
                PeekColumn(peek, model, PageContent(peek.html, peek.anchor, style = PageColors.peekStyle(face),
                                                    isDark = face.isDark))
            }
        }
    }
}

@Composable
private fun PeekColumn(peek: Peek, model: ScreenModel, content: PageContent) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            if (peek.opens) {
                TextButton(onClick = model.browser::openPeek) { Text(stringResource(R.string.open)) }
            } else {
                TextButton(onClick = model.browser::closePeek) { Text(stringResource(R.string.done)) }
            }
        }
        HorizontalDivider()
        PageWebView(content, onLink = peekLinkFollower(model),
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 60.dp))
    }
}

@Composable
private fun placement(tap: PeekPlacement.Point, window: IntSize, density: Density): PeekPlacement =
    remember(tap, window, density) { density.placement(tap, window) }

private fun Density.placement(tap: PeekPlacement.Point, window: IntSize) = PeekPlacement(
    tap = tap,
    window = PeekPlacement.Size(window.width, window.height),
    limit = PeekPlacement.Size(peekWidth.roundToPx(), peekHeight.roundToPx()),
    gap = peekGap.roundToPx(),
)

/** Puts the popover where its placement says, whatever it measures as its page loads. */
private class PeekPosition(private val placement: PeekPlacement) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val corner = placement.corner(PeekPlacement.Size(popupContentSize.width, popupContentSize.height))
        return IntOffset(corner.x, corner.y)
    }
}
