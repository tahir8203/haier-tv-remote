package com.remote.haiertv.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remote.haiertv.ui.theme.LocalRemoteColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pressable surface with a spring "squish" animation. [onPress] fires on release (scrolling cancels it)
 * ; if [onRepeat] is set, holding fires once at 400 ms, then repeats every 110 ms.
 */
@Composable
fun Pressable(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    color: Color = LocalRemoteColors.current.key,
    description: String,
    onPress: () -> Unit,
    onRepeat: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    val press by rememberUpdatedState(onPress)
    val repeat by rememberUpdatedState(onRepeat)
    val scope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(if (pressed) color.copy(alpha = 0.75f) else color)
            .semantics { role = Role.Button; contentDescription = description; onClick { press(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    var fired = false
                    // Hold: first press after 400 ms, then repeat every 110 ms.
                    val job = repeat?.let { r ->
                        scope.launch { delay(400); fired = true; press(); while (true) { delay(110); r() } }
                    }
                    // Tap: fire on release. A scroll gesture cancels (up == null) so nothing is sent.
                    val up = waitForUpOrCancellation()
                    job?.cancel()
                    pressed = false
                    if (up != null && !fired) press()
                }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun RoundKey(
    icon: ImageVector? = null,
    text: String? = null,
    description: String,
    size: Dp = 56.dp,
    color: Color = LocalRemoteColors.current.key,
    contentColor: Color = LocalRemoteColors.current.keyContent,
    onRepeat: (() -> Unit)? = null,
    onPress: () -> Unit,
) {
    Pressable(Modifier.size(size), CircleShape, color, description, onPress, onRepeat) {
        if (icon != null) Icon(icon, null, tint = contentColor, modifier = Modifier.size(size * 0.45f))
        else Text(text.orEmpty(), color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun PillKey(
    text: String,
    description: String = text,
    width: Dp = 72.dp,
    height: Dp = 34.dp,
    color: Color = LocalRemoteColors.current.key,
    contentColor: Color = LocalRemoteColors.current.keyContent,
    icon: ImageVector? = null,
    fontSize: Int = 13,
    onPress: () -> Unit,
) {
    Pressable(Modifier.width(width).height(height), RoundedCornerShape(50), color, description, onPress) {
        if (icon != null) Icon(icon, null, tint = contentColor, modifier = Modifier.size(height * 0.6f))
        else Text(text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = fontSize.sp, maxLines = 1)
    }
}

/** Vertical rocker like the VOL / CH keys on the Haier remote. */
@Composable
fun Rocker(
    label: String,
    topIcon: ImageVector,
    bottomIcon: ImageVector,
    onTop: () -> Unit, onTopRepeat: (() -> Unit)?,
    onBottom: () -> Unit, onBottomRepeat: (() -> Unit)?,
) {
    val c = LocalRemoteColors.current
    Box(Modifier.width(66.dp).height(150.dp).clip(RoundedCornerShape(33.dp)).background(c.key)) {
        Column(Modifier.fillMaxWidth()) {
            Pressable(Modifier.fillMaxWidth().height(62.dp), RoundedCornerShape(topStart = 33.dp, topEnd = 33.dp), c.key, "$label up", onTop, onTopRepeat) {
                Icon(topIcon, null, tint = c.keyContent, modifier = Modifier.size(28.dp))
            }
            Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.Center) {
                Text(label, color = c.keyContent.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Pressable(Modifier.fillMaxWidth().height(62.dp), RoundedCornerShape(bottomStart = 33.dp, bottomEnd = 33.dp), c.key, "$label down", onBottom, onBottomRepeat) {
                Icon(bottomIcon, null, tint = c.keyContent, modifier = Modifier.size(28.dp))
            }
        }
    }
}
