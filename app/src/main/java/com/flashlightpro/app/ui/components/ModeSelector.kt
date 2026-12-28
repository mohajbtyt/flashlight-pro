package com.flashlightpro.app.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flashlightpro.app.R
import com.flashlightpro.app.torch.LightMode

private data class ModeItem(
    val mode: LightMode,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
)

private val modes = listOf(
    ModeItem(LightMode.TORCH, R.string.mode_torch, R.drawable.ic_flashlight),
    ModeItem(LightMode.SOS, R.string.mode_sos, R.drawable.ic_sos),
    ModeItem(LightMode.STROBE, R.string.mode_strobe, R.drawable.ic_strobe),
    ModeItem(LightMode.SCREEN, R.string.mode_screen, R.drawable.ic_screen),
)

@Composable
fun ModeSelector(selected: LightMode, onSelect: (LightMode) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        modes.forEach { item ->
            val active = item.mode == selected
            val colors = MaterialTheme.colorScheme
            val background by animateColorAsState(
                if (active) colors.primaryContainer else colors.surfaceContainer,
                label = "modeBackground",
            )
            val content by animateColorAsState(
                if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                label = "modeContent",
            )
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(background)
                    .border(1.dp, if (active) colors.primary else Color.Transparent, shape)
                    .selectable(active, role = Role.Tab) { onSelect(item.mode) }
                    .heightIn(min = 72.dp)
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            ) {
                Icon(painterResource(item.icon), contentDescription = null, Modifier.size(24.dp), content)
                Text(
                    stringResource(item.label),
                    color = content,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
