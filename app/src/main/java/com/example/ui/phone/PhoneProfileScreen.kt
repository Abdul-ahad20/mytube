package com.example.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.model.AppSettings
import com.example.core.model.ContentRegionOption
import com.example.core.model.InterfaceMode
import com.example.core.model.LibraryTab
import com.example.core.model.PersonalizationSummary
import com.example.core.model.ThemeMode
import com.example.core.model.VideoCategory
import com.example.ui.components.MyTubeBrandMark
import com.example.ui.components.MyTubeProfileAvatar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneProfileScreen(
    settings: AppSettings,
    personalization: PersonalizationSummary,
    savedCount: Int,
    historyCount: Int,
    continueCount: Int,
    userEmail: String? = null,
    userPhotoUrl: String? = null,
    onOpenLibraryTab: (LibraryTab) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onToggleInterest: (VideoCategory) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onInterfaceModeChange: (InterfaceMode) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onRegionChange: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearWatchHistory: () -> Unit,
    onResetPersonalization: () -> Unit,
    onRefreshRecommendations: () -> Unit,
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var confirmResetPersonalization by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }

    val activeRegion = remember(settings.regionCode) {
        ContentRegionOption.fromCode(settings.regionCode)
    }

    val previewBanner = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_mytube_hero_banner)
    } else null

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_screen_list")
    ) {
        // Branded Consumer Profile Header
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box {
                    AsyncImage(
                        model = R.drawable.img_mytube_hero_banner,
                        contentDescription = null,
                        placeholder = previewBanner,
                        error = previewBanner,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x6608080A), Color(0xCC08080A), Color(0xFA101014))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MyTubeBrandMark()
                            IconButton(
                                onClick = { showEditNameDialog = true },
                                modifier = Modifier.testTag("edit_profile_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit profile name",
                                    tint = Color.White
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            MyTubeProfileAvatar(size = 64.dp, showBorder = true, photoUrl = userPhotoUrl)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = settings.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = userEmail?.takeIf { it.isNotBlank() } ?: "Synced MyTube account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileStatPill(
                                label = "Watched",
                                value = historyCount.toString(),
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenLibraryTab(LibraryTab.HISTORY) }
                            )
                            ProfileStatPill(
                                label = "Saved",
                                value = savedCount.toString(),
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenLibraryTab(LibraryTab.SAVED) }
                            )
                            ProfileStatPill(
                                label = "Interests",
                                value = settings.selectedInterests.size.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Library Quick Shortcuts
        item {
            SettingsCard(
                title = "Your Library",
                icon = Icons.Filled.PlayCircle,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ShortcutRow(
                    icon = Icons.Filled.History,
                    label = "Watch History",
                    subtitle = if (historyCount > 0) "$historyCount videos watched" else "View your watched videos",
                    onClick = { onOpenLibraryTab(LibraryTab.HISTORY) },
                    testTag = "profile_shortcut_history"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                ShortcutRow(
                    icon = Icons.Filled.Bookmark,
                    label = "Saved Videos",
                    subtitle = if (savedCount > 0) "$savedCount saved for later" else "Your watch-later collection",
                    onClick = { onOpenLibraryTab(LibraryTab.SAVED) },
                    testTag = "profile_shortcut_saved"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                ShortcutRow(
                    icon = Icons.Filled.PlayCircle,
                    label = "Continue Watching",
                    subtitle = if (continueCount > 0) "$continueCount in progress" else "Resume unfinished videos",
                    onClick = { onOpenLibraryTab(LibraryTab.CONTINUE) },
                    testTag = "profile_shortcut_continue"
                )
            }
        }

        // Personalization & Selectable Interests
        item {
            SettingsCard(
                title = "Personalization",
                icon = Icons.Filled.AutoAwesome,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Pick topics you love to tune your Recommended feed alongside your real watch and search activity.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoCategory.selectableInterests.forEach { category ->
                        val selected = settings.selectedInterests.contains(category.id)
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleInterest(category) },
                            label = { Text(category.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("interest_chip_${category.id}")
                        )
                    }
                }
                if (personalization.topCategories.isNotEmpty() || personalization.searchSignalsCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = buildString {
                            append("Learned from ${personalization.totalWatchEvents} watches")
                            if (personalization.searchSignalsCount > 0) {
                                append(" • ${personalization.searchSignalsCount} search topics")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onRefreshRecommendations) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh Feed")
                    }
                    TextButton(onClick = { confirmResetPersonalization = true }) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Appearance
        item {
            SettingsCard(
                title = "Appearance",
                icon = Icons.Filled.Palette,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Tv, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "Interface Preference",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(InterfaceMode.entries, key = { it.name }) { mode ->
                        FilterChip(
                            selected = settings.interfaceMode == mode,
                            onClick = { onInterfaceModeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("interface_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Language & Region
        item {
            SettingsCard(
                title = "Language & Region",
                icon = Icons.Filled.Language,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ShortcutRow(
                    icon = Icons.Filled.Language,
                    label = activeRegion.label,
                    subtitle = activeRegion.languageHint,
                    onClick = { showLanguageDialog = true },
                    testTag = "profile_language_row"
                )
            }
        }

        // Playback & Accessibility
        item {
            SettingsCard(
                title = "Playback & Experience",
                icon = Icons.Filled.PlayArrow,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ToggleRow(
                    title = "Autoplay next video",
                    subtitle = "Automatically play the next related video when playback ends",
                    checked = settings.autoplayEnabled,
                    onCheckedChange = onAutoplayChange,
                    testTag = "toggle_autoplay"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow(
                    title = "Reduce animations",
                    subtitle = "Use calmer transitions and lighter motion effects",
                    checked = settings.reducedMotion,
                    onCheckedChange = onReducedMotionChange,
                    testTag = "toggle_reduced_motion"
                )
            }
        }

        // Privacy & Data
        item {
            SettingsCard(
                title = "Privacy & Data",
                icon = Icons.Filled.Security,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ActionRow(Icons.Filled.DeleteOutline, "Clear search history", onClearSearchHistory)
                ActionRow(Icons.Filled.DeleteOutline, "Clear watch history", onClearWatchHistory)
                ActionRow(Icons.Filled.Security, "Privacy information") { showPrivacyDialog = true }
            }
        }

        // Account Actions (Sign Out & Account Deletion)
        item {
            SettingsCard(
                title = "Account",
                icon = Icons.Filled.Security,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = { confirmDeleteAccount = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_delete_account_button")
                ) {
                    Icon(
                        Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Account & Data", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // About MyTube
        item {
            SettingsCard(
                title = "About",
                icon = Icons.Filled.Info,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ShortcutRow(
                    icon = Icons.Filled.Info,
                    label = "About MyTube",
                    subtitle = "Version ${BuildConfig.VERSION_NAME}",
                    onClick = { showAboutDialog = true },
                    testTag = "profile_about_row"
                )
            }
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember { mutableStateOf(settings.displayName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Profile Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDisplayNameChange(nameInput)
                        showEditNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Choose Language & Region") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.height(320.dp)) {
                    items(ContentRegionOption.entries, key = { it.code }) { option ->
                        val selected = option.code.equals(settings.regionCode, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable {
                                    onRegionChange(option.code)
                                    showLanguageDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = option.languageHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About MyTube") },
            text = {
                Text(
                    "MyTube v${BuildConfig.VERSION_NAME}\n\n" +
                        "An independent video discovery and streaming experience crafted for Android phones, tablets, and Android TV. " +
                        "Embedded playback respects creator permissions and official player requirements."
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Cloud Sync") },
            text = {
                Text(
                    "Your profile, watch history, continue-watching progress, saved videos, and preferences are strictly isolated to your Google account and securely synced with Cloud Firestore. " +
                        "You can clear your history, sign out, or permanently delete your account and cloud data at any time."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } }
        )
    }

    if (confirmResetPersonalization) {
        AlertDialog(
            onDismissRequest = { confirmResetPersonalization = false },
            title = { Text("Reset personalization?") },
            text = { Text("This clears your selected interests and learned viewing preferences.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetPersonalization = false
                        onResetPersonalization()
                    }
                ) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetPersonalization = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out of MyTube?") },
            text = { Text("Your saved videos, watch history, and preferences stay securely stored in your account for when you sign back in.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Sign Out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAccount = false },
            title = { Text("Delete account permanently?") },
            text = { Text("This permanently deletes your MyTube profile, watch history, saved videos, and preferences. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAccount = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Account") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAccount = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.08f),
        modifier = modifier
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ShortcutRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
