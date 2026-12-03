package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.Announcement
import com.example.data.firebase.AnnouncementCategory
import com.example.ui.theme.AmberPreMarket
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.IndigoAfterHours
import com.example.ui.viewmodel.StockPulseUiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NoticesScreen(
    uiState: StockPulseUiState,
    onPublishAnnouncement: (
        title: String,
        content: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onUpdateAnnouncement: (
        announcementId: String,
        title: String,
        content: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onTogglePinned: (Announcement) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var editingNotice by remember { mutableStateOf<Announcement?>(null) }
    var deletingNotice by remember { mutableStateOf<Announcement?>(null) }

    val filteredAnnouncements = remember(uiState.announcements, selectedCategoryFilter) {
        val filter = selectedCategoryFilter
        if (filter == null) {
            uiState.announcements
        } else {
            uiState.announcements.filter { it.category.equals(filter, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header with Admin Badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notices_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.notices_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.isAdmin) {
                    Surface(
                        color = AmberPreMarket.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AmberPreMarket.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("admin_role_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = stringResource(R.string.notices_admin_badge),
                                tint = AmberPreMarket,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.notices_admin_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberPreMarket,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Inline Admin Composer Card (Visible ONLY to verified admins)
        if (uiState.isAdmin) {
            item {
                AdminAnnouncementComposerCard(
                    isSaving = uiState.isSavingAnnouncement,
                    onPublish = onPublishAnnouncement
                )
            }
        }

        // 3. Category Filter Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null },
                        label = { Text("전체 (${uiState.announcements.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("notice_filter_all")
                    )
                }
                items(AnnouncementCategory.entries) { category ->
                    val selected = selectedCategoryFilter == category.code
                    val accent = categoryAccentColor(category)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedCategoryFilter = if (selected) null else category.code
                        },
                        label = { Text(category.labelKo) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent
                        ),
                        modifier = Modifier.testTag("notice_filter_${category.code.lowercase()}")
                    )
                }
            }
        }

        // 4. Announcements Feed or Empty State
        if (filteredAnnouncements.isEmpty()) {
            item {
                NoticesEmptyCard(isAdmin = uiState.isAdmin)
            }
        } else {
            items(
                items = filteredAnnouncements,
                key = { it.id.ifBlank { "${it.title}_${it.createdAt?.seconds ?: 0L}" } }
            ) { announcement ->
                AnnouncementCard(
                    announcement = announcement,
                    isAdmin = uiState.isAdmin,
                    onTogglePinned = { onTogglePinned(announcement) },
                    onEdit = { editingNotice = announcement },
                    onDelete = { deletingNotice = announcement }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    // Edit Dialog for Admin
    val targetEdit = editingNotice
    if (targetEdit != null && uiState.isAdmin) {
        EditAnnouncementDialog(
            announcement = targetEdit,
            isSaving = uiState.isSavingAnnouncement,
            onDismiss = { editingNotice = null },
            onSave = { title, content, category, pinned ->
                onUpdateAnnouncement(targetEdit.id, title, content, category, pinned) { success ->
                    if (success) editingNotice = null
                }
            }
        )
    }

    // Delete Confirmation Dialog for Admin
    val targetDelete = deletingNotice
    if (targetDelete != null && uiState.isAdmin) {
        AlertDialog(
            onDismissRequest = { deletingNotice = null },
            title = { Text(stringResource(R.string.notices_delete_title)) },
            text = { Text(stringResource(R.string.notices_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAnnouncement(targetDelete)
                        deletingNotice = null
                    },
                    modifier = Modifier.testTag("confirm_delete_notice_button")
                ) {
                    Text(
                        text = stringResource(R.string.portfolio_delete_holding),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingNotice = null }) {
                    Text(stringResource(R.string.holding_cancel))
                }
            }
        )
    }
}

@Composable
private fun AdminAnnouncementComposerCard(
    isSaving: Boolean,
    onPublish: (
        title: String,
        content: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf(AnnouncementCategory.NOTICE.code) }
    var pinned by rememberSaveable { mutableStateOf(true) }

    val selectedCategory = AnnouncementCategory.fromCode(selectedCategoryName)
    val canSubmit = title.trim().isNotEmpty() && content.trim().isNotEmpty() && !isSaving

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, AmberPreMarket.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_notice_composer_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = AmberPreMarket,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.notices_compose_header),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "접기" else "펼치기",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AnnouncementCategory.entries) { cat ->
                            val isSelected = selectedCategory == cat
                            val accent = categoryAccentColor(cat)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategoryName = cat.code },
                                label = { Text(cat.labelKo) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.22f),
                                    selectedLabelColor = accent
                                ),
                                modifier = Modifier.testTag("composer_category_${cat.code.lowercase()}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 100) title = it },
                        label = { Text(stringResource(R.string.notices_title_label)) },
                        singleLine = true,
                        supportingText = { Text("${title.length} / 100") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_notice_title_input")
                    )

                    OutlinedTextField(
                        value = content,
                        onValueChange = { if (it.length <= 2000) content = it },
                        label = { Text(stringResource(R.string.notices_content_label)) },
                        minLines = 3,
                        maxLines = 6,
                        supportingText = { Text("${content.length} / 2000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_notice_content_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Switch(
                                checked = pinned,
                                onCheckedChange = { pinned = it },
                                modifier = Modifier.testTag("admin_notice_pin_switch")
                            )
                            Text(
                                text = stringResource(R.string.notices_pin_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                onPublish(title, content, selectedCategory, pinned) { success ->
                                    if (success) {
                                        title = ""
                                        content = ""
                                    }
                                }
                            },
                            enabled = canSubmit,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("admin_notice_publish_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.notices_publish_button))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    announcement: Announcement,
    isAdmin: Boolean,
    onTogglePinned: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = AnnouncementCategory.fromCode(announcement.category)
    val accent = categoryAccentColor(category)
    val borderColor = if (announcement.pinned) {
        AmberPreMarket.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_card_${announcement.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnnouncementCategoryBadge(category = category)
                    if (announcement.pinned) {
                        Surface(
                            color = AmberPreMarket.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "고정 공지",
                                    tint = AmberPreMarket,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "고정",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPreMarket,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = formatNoticeTimestamp(announcement.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = announcement.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "작성자: ${announcement.authorName.ifBlank { "관리자" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.copy(alpha = 0.85f)
                )

                if (isAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onTogglePinned,
                            modifier = Modifier.testTag("notice_pin_button_${announcement.id}")
                        ) {
                            Icon(
                                imageVector = if (announcement.pinned) {
                                    Icons.Filled.PushPin
                                } else {
                                    Icons.Outlined.PushPin
                                },
                                contentDescription = if (announcement.pinned) "상단 고정 해제" else "상단 고정",
                                tint = if (announcement.pinned) {
                                    AmberPreMarket
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("notice_edit_button_${announcement.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "공지 수정",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("notice_delete_button_${announcement.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "공지 삭제",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnnouncementCategoryBadge(
    category: AnnouncementCategory,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(category)
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Text(
            text = category.labelKo,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun NoticesEmptyCard(isAdmin: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = stringResource(R.string.notices_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(
                    if (isAdmin) R.string.notices_empty_desc_admin else R.string.notices_empty_desc_user
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditAnnouncementDialog(
    announcement: Announcement,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, category: AnnouncementCategory, pinned: Boolean) -> Unit
) {
    var title by remember(announcement.id) { mutableStateOf(announcement.title) }
    var content by remember(announcement.id) { mutableStateOf(announcement.content) }
    var selectedCategory by remember(announcement.id) {
        mutableStateOf(AnnouncementCategory.fromCode(announcement.category))
    }
    var pinned by remember(announcement.id) { mutableStateOf(announcement.pinned) }

    val canSave = title.trim().isNotEmpty() && content.trim().isNotEmpty() && !isSaving

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notices_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AnnouncementCategory.entries) { cat ->
                        val isSelected = selectedCategory == cat
                        val accent = categoryAccentColor(cat)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelKo) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text(stringResource(R.string.notices_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 2000) content = it },
                    label = { Text(stringResource(R.string.notices_content_label)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.notices_pin_label),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, selectedCategory, pinned) },
                enabled = canSave,
                modifier = Modifier.testTag("save_edited_notice_button")
            ) {
                Text(stringResource(R.string.holding_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.holding_cancel))
            }
        }
    )
}

fun categoryAccentColor(category: AnnouncementCategory): Color = when (category) {
    AnnouncementCategory.NOTICE -> ElectricCyan
    AnnouncementCategory.MARKET -> EmeraldPulse
    AnnouncementCategory.UPDATE -> IndigoAfterHours
    AnnouncementCategory.EVENT -> AmberPreMarket
}

private fun formatNoticeTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "방금 전"
    val formatter = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA)
    return formatter.format(timestamp.toDate())
}
