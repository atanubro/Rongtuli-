package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ProjectEntity
import com.example.data.SavedExportEntity
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioRose
import java.io.File

data class HomeToolAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentStart: Color,
    val accentEnd: Color,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    savedExports: List<SavedExportEntity>,
    recoverableDraft: ProjectEntity?,
    onEditPhoto: () -> Unit,
    onCameraCapture: () -> Unit,
    onTrySample: () -> Unit,
    onOpenCollage: () -> Unit,
    onOpenBgRemover: () -> Unit,
    onOpenBgChanger: () -> Unit,
    onOpenObjectRemover: () -> Unit,
    onOpenEnhancer: () -> Unit,
    onOpenResizer: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenCompressor: () -> Unit,
    onOpenBatchProcessor: () -> Unit,
    onOpenPassport: () -> Unit,
    onOpenTextOnPhoto: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onSeeAllProjects: () -> Unit,
    onSeeAllSaved: () -> Unit,
    onOpenSavedInEditor: (SavedExportEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStudioStrings.current

    val smartProTools = listOf(
        HomeToolAction("edit_photo", strings.editPhoto, "Full Pro Workspace", Icons.Filled.Tune, Color(0xFF2563EB), Color(0xFF06B6D4), onEditPhoto),
        HomeToolAction("camera_capture", strings.cameraCapture, "Shoot & Retouch", Icons.Filled.CameraAlt, Color(0xFF0EA5E9), Color(0xFF38BDF8), onCameraCapture),
        HomeToolAction("bg_remover", strings.bgRemover, "On-Device ML Cutout", Icons.Filled.ContentCut, Color(0xFF7C3AED), Color(0xFFEC4899), onOpenBgRemover),
        HomeToolAction("bg_changer", strings.bgChanger, "Backdrop & Blur", Icons.Filled.Landscape, Color(0xFF059669), Color(0xFF22D3EE), onOpenBgChanger),
        HomeToolAction("object_remover", strings.objectRemover, "Inpaint & Clean", Icons.Filled.CleaningServices, Color(0xFFE11D48), Color(0xFFFB7185), onOpenObjectRemover),
        HomeToolAction("photo_enhancer", strings.photoEnhancer, "Auto Tone & HDR", Icons.Filled.AutoFixHigh, Color(0xFFD97706), Color(0xFFFBBF24), onOpenEnhancer)
    )

    val studioUtilities = listOf(
        HomeToolAction("batch_processor", strings.batchProcessor, "Bulk Filters & Edits", Icons.Filled.Collections, Color(0xFF0891B2), Color(0xFF3B82F6), onOpenBatchProcessor),
        HomeToolAction("photo_collage", strings.photoCollage, "Up to 20 Photos", Icons.Filled.GridView, Color(0xFF4F46E5), Color(0xFF818CF8), onOpenCollage),
        HomeToolAction("passport_photo", strings.passportPhoto, "ID, Guides & PDF", Icons.Filled.Badge, Color(0xFF0284C7), Color(0xFF2DD4BF), onOpenPassport),
        HomeToolAction("text_on_photo", strings.textOnPhoto, "Fonts & Watermarks", Icons.Filled.Title, Color(0xFFEA580C), Color(0xFFF59E0B), onOpenTextOnPhoto),
        HomeToolAction("social_templates", strings.socialTemplates, "IG, YT & Print", Icons.Filled.Dashboard, Color(0xFFDB2777), Color(0xFFA855F7), onOpenTemplates),
        HomeToolAction("image_resizer", strings.imageResizer, "Pixels, % & DPI", Icons.Filled.PhotoSizeSelectLarge, Color(0xFF0D9488), Color(0xFF34D399), onOpenResizer),
        HomeToolAction("image_converter", strings.imageConverter, "JPG, PNG, WebP, BMP", Icons.Filled.SwapHoriz, Color(0xFF2563EB), Color(0xFF60A5FA), onOpenConverter),
        HomeToolAction("photo_compressor", strings.photoCompressor, "Target KB / MB", Icons.Filled.Compress, Color(0xFFCA8A04), Color(0xFFFACC15), onOpenCompressor)
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Luxury Darkroom Hero Card
        item {
            StudioHeroHeader(
                onEditPhoto = onEditPhoto,
                onCameraCapture = onCameraCapture,
                onTrySample = onTrySample
            )
        }

        // 2. Draft Recovery Banner if available
        if (recoverableDraft != null) {
            item {
                DraftRecoveryBanner(
                    draft = recoverableDraft,
                    onResume = { onOpenProject(recoverableDraft) }
                )
            }
        }

        // 3. Pro Editing Suite Grid (2-column tactile 3D glass cards)
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(title = strings.proTools)
                Spacer(Modifier.height(12.dp))
                ToolCardGrid(items = smartProTools)
            }
        }

        // 4. Creative & Utility Studios Grid
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(title = strings.creativeSuites)
                Spacer(Modifier.height(12.dp))
                ToolCardGrid(items = studioUtilities)
            }
        }

        // 5. Recent Projects Strip
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(title = strings.recentProjects)
                    TextButton(
                        onClick = onSeeAllProjects,
                        modifier = Modifier.testTag("home_see_all_projects")
                    ) {
                        Text(strings.seeAll)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                if (projects.isEmpty()) {
                    EmptyStripCard(message = strings.noProjectsYet, icon = Icons.Filled.PhotoLibrary)
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(projects.take(10), key = { it.id }) { proj ->
                            RecentProjectMiniCard(project = proj, onClick = { onOpenProject(proj) })
                        }
                    }
                }
            }
        }

        // 6. Saved Images Strip
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(title = strings.savedImages)
                    TextButton(
                        onClick = onSeeAllSaved,
                        modifier = Modifier.testTag("home_see_all_saved")
                    ) {
                        Text(strings.seeAll)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                if (savedExports.isEmpty()) {
                    EmptyStripCard(message = strings.noSavedYet, icon = Icons.Filled.Image)
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(savedExports.take(10), key = { it.id }) { exp ->
                            SavedExportMiniCard(export = exp, onClick = { onOpenSavedInEditor(exp) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioHeroHeader(
    onEditPhoto: () -> Unit,
    onCameraCapture: () -> Unit,
    onTrySample: () -> Unit
) {
    val strings = LocalStudioStrings.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(ElectricBlue.copy(alpha = 0.55f), StudioCyan.copy(alpha = 0.25f))),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_hero_1796529283167),
            contentDescription = "Photo Studio Pro darkroom optical lens banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(226.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(226.dp)
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xF0070B14),
                        0.58f to Color(0xCC0A1120),
                        1.0f to Color(0x550A1120)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ElectricBlue.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(13.dp))
                    Text(
                        text = strings.offlineBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE0F2FE)
                    )
                }
            }

            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFCBD5E1)
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onEditPhoto,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("hero_edit_photo_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.editPhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = onCameraCapture,
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("hero_camera_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0x38FFFFFF),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.cameraCapture, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            OutlinedButton(
                onClick = onTrySample,
                modifier = Modifier
                    .height(38.dp)
                    .testTag("hero_try_sample_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.trySample, style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

@Composable
private fun DraftRecoveryBanner(draft: ProjectEntity, onResume: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onResume)
            .testTag("draft_recovery_banner"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Resume Unfinished Draft", style = MaterialTheme.typography.titleSmall)
                Text(draft.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Continue", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ToolCardGrid(items: List<HomeToolAction>) {
    val rows = items.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { item ->
                    ProFeatureCard(item = item, modifier = Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProFeatureCard(item: HomeToolAction, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(18.dp), ambientColor = item.accentStart.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = item.onClick)
            .testTag("home_tool_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 3D layered luminous icon badge
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(8.dp, RoundedCornerShape(14.dp), spotColor = item.accentStart)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(item.accentStart, item.accentEnd))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun EmptyStripCard(message: String, icon: ImageVector) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecentProjectMiniCard(project: ProjectEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("recent_project_${project.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column {
            AsyncImage(
                model = File(project.thumbnailPath),
                contentDescription = project.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(project.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${project.width}×${project.height}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SavedExportMiniCard(export: SavedExportEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("saved_export_${export.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column {
            Box {
                AsyncImage(
                    model = File(export.filePath),
                    contentDescription = export.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xBB070B14)
                ) {
                    Text(
                        export.format,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "${export.fileSizeBytes / 1024} KB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp)
            )
        }
    }
}
