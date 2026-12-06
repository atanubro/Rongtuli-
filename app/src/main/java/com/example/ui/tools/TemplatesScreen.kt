package com.example.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.StudioViewModel

private data class SocialTemplateItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val width: Int,
    val height: Int,
    val gradStart: Int,
    val gradEnd: Int,
    val accent: Int
)

private val SOCIAL_TEMPLATES = listOf(
    SocialTemplateItem("ig_post", "Instagram Post", "1080 × 1080 px", 1080, 1080, 0xFF1E3A8A.toInt(), 0xFF7C3AED.toInt(), 0xFF38BDF8.toInt()),
    SocialTemplateItem("ig_story", "Instagram Story", "1080 × 1920 px", 1080, 1920, 0xFF0F172A.toInt(), 0xFFEC4899.toInt(), 0xFFFDE68A.toInt()),
    SocialTemplateItem("fb_post", "Facebook Post", "1200 × 630 px", 1200, 630, 0xFF1D4ED8.toInt(), 0xFF0EA5E9.toInt(), 0xFFFFFFFF.toInt()),
    SocialTemplateItem("fb_cover", "Facebook Cover", "820 × 312 px", 1230, 468, 0xFF0B1120.toInt(), 0xFF1E40AF.toInt(), 0xFF22D3EE.toInt()),
    SocialTemplateItem("wa_status", "WhatsApp Status", "1080 × 1920 px", 1080, 1920, 0xFF065F46.toInt(), 0xFF10B981.toInt(), 0xFFD1FAE5.toInt()),
    SocialTemplateItem("wa_dp", "WhatsApp Profile", "800 × 800 px", 800, 800, 0xFF0F766E.toInt(), 0xFF06B6D4.toInt(), 0xFFFFFFFF.toInt()),
    SocialTemplateItem("yt_thumb", "YouTube Thumbnail", "1280 × 720 px", 1280, 720, 0xFF991B1B.toInt(), 0xFFEA580C.toInt(), 0xFFFACC15.toInt()),
    SocialTemplateItem("yt_banner", "YouTube Banner", "2048 × 1152 px", 1600, 900, 0xFF111827.toInt(), 0xFFDC2626.toInt(), 0xFF60A5FA.toInt()),
    SocialTemplateItem("poster", "Event Poster", "1200 × 1600 px", 1200, 1600, 0xFF312E81.toInt(), 0xFF0F172A.toInt(), 0xFFF59E0B.toInt()),
    SocialTemplateItem("invitation", "Invitation Card", "1200 × 1600 px", 1200, 1600, 0xFF4C0519.toInt(), 0xFF9D174D.toInt(), 0xFFFDE68A.toInt()),
    SocialTemplateItem("greeting", "Greeting Card", "1400 × 1000 px", 1400, 1000, 0xFF0369A1.toInt(), 0xFF4F46E5.toInt(), 0xFF67E8F9.toInt()),
    SocialTemplateItem("wallpaper", "HD Wallpaper", "1080 × 1920 px", 1080, 1920, 0xFF070B14.toInt(), 0xFF1E3A8A.toInt(), 0xFF22D3EE.toInt()),
    SocialTemplateItem("biz_card", "Business Card", "1050 × 600 px", 1050, 600, 0xFF0F172A.toInt(), 0xFF334155.toInt(), 0xFF38BDF8.toInt())
)

@Composable
fun TemplatesScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onTemplateCreated: () -> Unit
) {
    var customW by remember { mutableStateOf("1080") }
    var customH by remember { mutableStateOf("1350") }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column {
                Text("Social Media & Print Templates", style = MaterialTheme.typography.titleLarge)
                Text("Opens directly as editable multi-layer canvas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Custom Canvas Quick Creator
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customW,
                    onValueChange = { customW = it.filter(Char::isDigit) },
                    label = { Text("W (px)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customH,
                    onValueChange = { customH = it.filter(Char::isDigit) },
                    label = { Text("H (px)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val w = customW.toIntOrNull()?.coerceIn(320, 2048) ?: 1080
                        val h = customH.toIntOrNull()?.coerceIn(320, 2048) ?: 1350
                        viewModel.openTemplateCanvas(
                            title = "Custom Design",
                            subtitle = "${w}×${h} Studio Canvas",
                            width = w,
                            height = h,
                            gradStart = 0xFF0B1120.toInt(),
                            gradEnd = 0xFF1D4ED8.toInt(),
                            accentColor = 0xFF22D3EE.toInt(),
                            onReady = onTemplateCreated
                        )
                    },
                    modifier = Modifier.testTag("templates_custom_create_btn")
                ) { Text("Create") }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(SOCIAL_TEMPLATES, key = { it.id }) { tpl ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            viewModel.openTemplateCanvas(
                                title = tpl.name,
                                subtitle = "Edit, Enhance, Create.",
                                width = tpl.width,
                                height = tpl.height,
                                gradStart = tpl.gradStart,
                                gradEnd = tpl.gradEnd,
                                accentColor = tpl.accent,
                                onReady = onTemplateCreated
                            )
                        }
                        .testTag("template_card_${tpl.id}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.35f)
                                .background(Brush.linearGradient(listOf(Color(tpl.gradStart), Color(tpl.gradEnd)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
                                Text(tpl.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Spacer(Modifier.height(4.dp))
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0x44000000)) {
                                    Text(
                                        tpl.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(tpl.accent),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Tap to customize",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}
