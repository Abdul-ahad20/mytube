package com.example.ui.phone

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.UiState
import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.ui.components.ErrorStateView
import com.example.ui.components.SkeletonVideoList
import com.example.ui.components.VideoRowCard

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PhoneExploreScreen(
    selectedCategory: VideoCategory,
    videosState: UiState<List<VideoItem>>,
    onCategorySelected: (VideoCategory, Boolean) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onNotInterested: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = VideoCategory.entries

    LaunchedEffect(Unit) {
        if (videosState is UiState.Idle) {
            onCategorySelected(selectedCategory, false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Explore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Explore",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onCategorySelected(selectedCategory, true) },
                modifier = Modifier.testTag("explore_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh category feed",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories, key = { it.id }) { cat ->
                val active = cat == selectedCategory
                val (startColor, endColor) = categoryAccentColors(cat)
                val label = if (cat == VideoCategory.ALL) "Trending" else cat.label
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (active) Brush.linearGradient(listOf(startColor, endColor))
                            else Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainer,
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )
                        )
                        .clickable { onCategorySelected(cat, false) }
                        .testTag("explore_cat_${cat.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = categoryIcon(cat),
                            contentDescription = null,
                            tint = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val heading = if (selectedCategory == VideoCategory.ALL) "Trending Highlights" else "${selectedCategory.label} Highlights"
        Text(
            text = heading,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = false,
            onRefresh = { onCategorySelected(selectedCategory, true) },
            modifier = Modifier.weight(1f)
        ) {
            when (videosState) {
                UiState.Idle, UiState.Loading -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item { SkeletonVideoList(count = 6) }
                    }
                }
                is UiState.Error -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            ErrorStateView(
                                error = videosState.error,
                                onRetry = { onCategorySelected(selectedCategory, true) },
                                onOpenLibrary = onOpenLibrary
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(videosState.data, key = { it.id }) { video ->
                            VideoRowCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onSaveToggle = { onSaveToggle(video) },
                                onNotInterested = { onNotInterested(video) },
                                onOpenInYouTube = { onOpenInYouTube(video) }
                            )
                        }
                    }
                }
            }
        }
    }
}

fun categoryIcon(cat: VideoCategory): ImageVector = when (cat) {
    VideoCategory.ALL -> Icons.Filled.LocalFireDepartment
    VideoCategory.MUSIC -> Icons.Filled.MusicNote
    VideoCategory.GAMING -> Icons.Filled.SportsEsports
    VideoCategory.TECHNOLOGY -> Icons.Filled.Devices
    VideoCategory.ENTERTAINMENT -> Icons.Filled.LiveTv
    VideoCategory.EDUCATION -> Icons.Filled.School
    VideoCategory.SPORTS -> Icons.Filled.SportsSoccer
    VideoCategory.NEWS -> Icons.Filled.Newspaper
    VideoCategory.SCIENCE -> Icons.Filled.Science
    VideoCategory.FILM -> Icons.Filled.Movie
}

private fun categoryAccentColors(cat: VideoCategory): Pair<Color, Color> = when (cat) {
    VideoCategory.ALL -> Color(0xFFFF1F3D) to Color(0xFFB80F26)
    VideoCategory.MUSIC -> Color(0xFFFF2D55) to Color(0xFFA80D3E)
    VideoCategory.GAMING -> Color(0xFF6E3AFF) to Color(0xFF3E18A6)
    VideoCategory.TECHNOLOGY -> Color(0xFF0A84FF) to Color(0xFF0040A8)
    VideoCategory.ENTERTAINMENT -> Color(0xFFFF6B00) to Color(0xFFC43D00)
    VideoCategory.EDUCATION -> Color(0xFF12B886) to Color(0xFF087F5B)
    VideoCategory.SPORTS -> Color(0xFF30D158) to Color(0xFF128031)
    VideoCategory.NEWS -> Color(0xFFFF453A) to Color(0xFF9C1616)
    VideoCategory.SCIENCE -> Color(0xFF32ADE6) to Color(0xFF0B6294)
    VideoCategory.FILM -> Color(0xFFE0316A) to Color(0xFF8C143D)
}
