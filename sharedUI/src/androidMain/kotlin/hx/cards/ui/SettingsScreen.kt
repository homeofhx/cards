package hx.cards.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hx.cards.LibraryPalette
import kotlin.math.roundToInt

@Composable
internal fun SettingsScreen(onBack: () -> Unit, onChange: (LibrarySettings) -> Unit) {
    val settings = LocalLibrarySettings.current
    Scaffold(
        modifier = Modifier.systemNavigationBarBackground(),
        topBar = { BackTopBar("Settings", onBack, boldTitle = true) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionTitle("Customization")
            ChoiceRow("Appearance", Appearance.entries, settings.appearance) {
                onChange(settings.copy(appearance = it))
            }
            ColorRow(settings, onChange)
            ChoiceRow("Density", GridDensity.entries, settings.density) {
                onChange(settings.copy(density = it))
            }
            HorizontalDivider()
            SectionTitle("General")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Hide:")
                CheckOption("card name", settings.hideCardName) { onChange(settings.copy(hideCardName = it)) }
                CheckOption("deck name", settings.hideDeckName) { onChange(settings.copy(hideDeckName = it)) }
            }
            CheckOption("Fullscreen card view first", settings.fullscreenFirst) {
                onChange(settings.copy(fullscreenFirst = it))
            }
            CheckOption("Speed up scanning", settings.speedUpScanning) {
                onChange(settings.copy(speedUpScanning = it))
            }
            CheckOption("Transparent system navigation bar", settings.transparentNavigationBar) {
                onChange(settings.copy(transparentNavigationBar = it))
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun <T : Enum<T>> ChoiceRow(title: String, choices: List<T>, selected: T, onChange: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, modifier = Modifier.weight(0.32f))
        SingleChoiceSegmentedButtonRow(Modifier.weight(0.68f)) {
            choices.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = choice == selected,
                    onClick = { onChange(choice) },
                    shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                    border = if (choice == selected) {
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    },
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                    icon = {},
                    label = { Text(choice.name, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
    }
}

@Composable
private fun CheckOption(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(label)
    }
}

private fun hex(rgb: Int) = "%06X".format(rgb)

@Composable
private fun ColorRow(settings: LibrarySettings, onChange: (LibrarySettings) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val presets = LibraryPalette.presets
    val selected = settings.color
    val selectedIndex = when (selected) {
        DeviceDefault -> 0
        CustomColor -> presets.size + 1
        else -> presets.indexOf(selected) + 1
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Color", modifier = Modifier.weight(0.32f))
        LazyRow(
            Modifier.weight(0.68f).selectableGroup(),
            state = rememberLazyListState((selectedIndex - 1).coerceAtLeast(0)),
        ) {
            item {
                Swatch("Device Default", selected == DeviceDefault, { onChange(settings.copy(color = DeviceDefault)) }) {
                    Icon(Icons.Default.PhoneAndroid, null)
                }
            }
            items(presets) { rgb ->
                Swatch("#${hex(rgb)}", selected == rgb, { onChange(settings.copy(color = rgb)) }, rgb) {
                    if (selected == rgb) Icon(Icons.Default.Check, null, tint = Color.Black)
                }
            }
            item {
                Swatch("Custom color", selected == CustomColor, { picking = true }, settings.customColor) {
                    val ink = if (LibraryPalette.prefersDarkText(settings.customColor)) Color.Black else Color.White
                    Icon(Icons.Default.Colorize, null, tint = ink)
                }
            }
        }
    }

    if (picking) {
        ColorDialog(settings.customColor, onDismiss = { picking = false }) {
            picking = false
            onChange(settings.copy(color = CustomColor, customColor = it))
        }
    }
}

@Composable
private fun Swatch(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    rgb: Int? = null,
    content: @Composable () -> Unit,
) {
    val ring = if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier
    Box(
        Modifier.size(48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(2.dp).then(ring).padding(4.dp)
            .background(rgb?.let(::rgbColor) ?: MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ColorDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(hex(initial)) }
    val rgb = if (input.length == 6) input.toIntOrNull(16) else null
    val preview = rgb ?: initial
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom color") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(48.dp).background(rgbColor(preview), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { value ->
                            val text = value.removePrefix("#")
                            if (text.length <= 6 && text.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                                input = text.uppercase()
                            }
                        },
                        label = { Text("Hex") },
                        prefix = { Text("#") },
                        singleLine = true,
                        isError = rgb == null,
                    )
                }
                listOf("Red", "Green", "Blue").forEachIndexed { index, label ->
                    val shift = 16 - 8 * index
                    val value = preview shr shift and 255
                    Text("$label $value", modifier = Modifier.padding(top = 12.dp))
                    Slider(
                        value = value.toFloat(),
                        valueRange = 0f..255f,
                        onValueChange = { input = hex(preview + ((it.roundToInt() - value) shl shift)) },
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = rgb != null, onClick = { rgb?.let(onConfirm) }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
