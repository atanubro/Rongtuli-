package com.example.ui.settings

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.StudioSettings
import com.example.engine.ExportFormat
import com.example.engine.OnDeviceMlEngine
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.ThemePreference
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    cacheBytes: Long,
    storageBytes: Long,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onFormatChange: (ExportFormat) -> Unit,
    onQualityChange: (Int) -> Unit,
    onAutoSaveChange: (Boolean) -> Unit,
    onTextScaleChange: (Float) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStudioStrings.current
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf("") }

    fun openInfo(title: String, body: String) {
        infoDialogTitle = title
        infoDialogBody = body
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.settings, style = MaterialTheme.typography.headlineMedium)
            Text(
                "${strings.appTitle} v1.0.0 • ${strings.developedBy}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Language Selection
        item {
            SettingsCard(title = strings.language, icon = Icons.Filled.Language) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang.nativeLabel) },
                            modifier = Modifier.testTag("settings_lang_${lang.code}")
                        )
                    }
                }
            }
        }

        // Theme & Text Size
        item {
            SettingsCard(title = strings.theme, icon = Icons.Filled.DarkMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { theme ->
                        FilterChip(
                            selected = settings.theme == theme,
                            onClick = { onThemeChange(theme) },
                            label = { Text(theme.label) },
                            modifier = Modifier.testTag("settings_theme_${theme.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.FormatSize, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(strings.textSize, style = MaterialTheme.typography.titleSmall)
                    }
                    Text("${(settings.textScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.textScale,
                    onValueChange = onTextScaleChange,
                    valueRange = 0.85f..1.20f,
                    steps = 6,
                    modifier = Modifier.testTag("settings_text_scale_slider")
                )
            }
        }

        // Export Defaults & Auto-Save
        item {
            SettingsCard(title = "Export & Workflow", icon = Icons.Filled.HighQuality) {
                Text(strings.defaultFormat, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ExportFormat.JPEG, ExportFormat.PNG, ExportFormat.WEBP_LOSSY).forEach { fmt ->
                        FilterChip(
                            selected = settings.defaultExportFormat == fmt,
                            onClick = { onFormatChange(fmt) },
                            label = { Text(fmt.label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.defaultQuality, style = MaterialTheme.typography.titleSmall)
                    Text("${settings.defaultQuality}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.defaultQuality.toFloat(),
                    onValueChange = { onQualityChange(it.roundToInt()) },
                    valueRange = 0f..100f
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(strings.autoSave, style = MaterialTheme.typography.titleSmall)
                            Text("Automatically protects unfinished edits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = settings.autoSaveEnabled, onCheckedChange = onAutoSaveChange)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Save Location: ${settings.defaultSaveFolder}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // On-Device ML Models Status
        item {
            SettingsCard(title = strings.aiModels, icon = Icons.Filled.Memory) {
                OnDeviceMlEngine.availableModels.forEachIndexed { idx, model ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = StudioEmerald, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.name, style = MaterialTheme.typography.titleSmall)
                            Text("${model.engine} • v${model.version} • Offline Ready", style = MaterialTheme.typography.labelSmall, color = StudioEmerald)
                            Text(model.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Storage & Cache Management
        item {
            SettingsCard(title = strings.storageCache, icon = Icons.Filled.Storage) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Projects & Saved Exports", style = MaterialTheme.typography.bodyMedium)
                    Text(formatBytes(storageBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Temporary Cache", style = MaterialTheme.typography.bodyMedium)
                    Text(formatBytes(cacheBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier.fillMaxWidth().testTag("settings_clear_cache_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.clearCache)
                }
            }
        }

        // Help, Legal, Share & About
        item {
            SettingsCard(title = strings.aboutApp, icon = Icons.Filled.Info) {
                SettingsRowLink(strings.howToUse, Icons.Filled.HelpOutline) {
                    openInfo(
                        strings.howToUse,
                        "1. Tap Edit Photo, Camera, or Try Sample to enter the Pro Workspace.\n" +
                            "2. Use the 12-tool dock (Adjust, Crop, Filters, Effects, Background, Retouch, Drawing, Text, Stickers, Frames, Layers, Resize).\n" +
                            "3. Every edit is non-destructive — use Undo/Redo, Compare Before/After, or manage Layers anytime.\n" +
                            "4. Export safely to Pictures/Rongtuli in JPG, PNG, WebP, BMP, ICO, or printable Passport PDF without overwriting your original photo."
                    )
                }
                SettingsRowLink(strings.privacyPolicy, Icons.Filled.Policy) {
                    openInfo(
                        strings.privacyPolicy,
                        "Rongtuli (রঙতুলি) processes 100% of your photos locally on your device. No images, facial landmarks, or personal files are uploaded to external servers. Media selection uses Android's zero-permission Photo Picker, and GPS location metadata is stripped from exports by default."
                    )
                }
                SettingsRowLink(strings.termsConditions, Icons.Filled.Description) {
                    openInfo(
                        strings.termsConditions,
                        "Rongtuli (রঙতুলি) is provided as an offline professional image editing suite. You retain 100% ownership and copyright of all images and creative projects you produce."
                    )
                }
                SettingsRowLink(strings.shareApp, Icons.Filled.Share) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Edit, Enhance, Create offline with Rongtuli (রঙতুলি) – Image Editor! Developed by Atanu Ghosh.")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, strings.shareApp))
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Rongtuli (রঙতুলি) – Image Editor", style = MaterialTheme.typography.titleSmall)
                        Text("Version 1.0.0 (Build 1)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(strings.developedBy, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    infoDialogTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = { Text(title) },
            text = { Text(infoDialogBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { infoDialogTitle = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsRowLink(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    return String.format("%.2f MB", kb / 1024.0)
}
