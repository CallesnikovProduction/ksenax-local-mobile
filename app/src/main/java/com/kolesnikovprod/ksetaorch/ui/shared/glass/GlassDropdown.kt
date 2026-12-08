package com.kolesnikovprod.ksetaorch.ui.shared.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/**
 * Controlled typed options with local popup state only. Closes the popup before
 * invoking the owner callback; labels never serve as option identities.
 * @param compact narrows the anchor and popup for short numeric values such as 4K.
 * @since 0.4
 */
@Composable
internal fun <T : Any> GlassDropdown(
    theme: KsenaxThemeVisuals,
    value: String,
    options: List<T>,
    selectedOption: T?,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    optionEnabled: (T) -> Boolean = { true },
    compact: Boolean = false,
) {
    val tokens = glassTokens(theme)
    var expanded by rememberSaveable { mutableStateOf(false) }
    val menuState = stringResource(if (expanded) R.string.settings_controls_expanded else R.string.settings_controls_collapsed)
    Box(modifier.widthIn(min = if (compact) 96.dp else 120.dp, max = if (compact) 104.dp else 160.dp)) {
        GlassSurface(theme, Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { stateDescription = menuState },
            onClick = { expanded = true }, enabled = options.isNotEmpty(), control = true) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(value, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 14.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.ExpandMore, null, tint = tokens.secondary, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp), containerColor = tokens.surface,
            tonalElevation = 0.dp, shadowElevation = 8.dp,
            modifier = Modifier.widthIn(min = if (compact) 104.dp else 120.dp, max = if (compact) 128.dp else 280.dp)) {
            options.forEach { option ->
                val isSelected = selectedOption == option
                DropdownMenuItem(
                    text = { Text(optionLabel(option), fontFamily = KsenaxFontFamily.MANROPE,
                        fontSize = 14.sp, lineHeight = 21.sp) },
                    onClick = { expanded = false; onOptionSelected(option) },
                    enabled = optionEnabled(option),
                    colors = MenuDefaults.itemColors(textColor = if (isSelected) tokens.accent else tokens.text,
                        disabledTextColor = tokens.secondary.copy(alpha = 0.45f)),
                    trailingIcon = {
                        if (isSelected) Icon(Icons.Outlined.Check, null, tint = tokens.accent,
                            modifier = Modifier.size(20.dp))
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                        .background(if (isSelected) tokens.accent.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent,
                            RoundedCornerShape(8.dp)).semantics {
                        selected = isSelected
                        role = if (selectedOption == null) Role.Button else Role.RadioButton
                    },
                )
            }
        }
    }
}
