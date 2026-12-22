package com.ipvio.rcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ipvio.rcontrol.data.CategoryItem
import com.ipvio.rcontrol.data.EpisodeItem
import com.ipvio.rcontrol.data.MediaItem
import com.ipvio.rcontrol.data.SearchResponse
import com.ipvio.rcontrol.data.TitleInfo
import com.ipvio.rcontrol.ui.i18n.UiStrings
import com.ipvio.rcontrol.ui.theme.RControlTheme
import com.ipvio.rcontrol.vm.SearchFilter

@Composable
fun SearchScreen(
    query: String,
    filter: SearchFilter,
    loading: Boolean,
    response: SearchResponse,
    movieCategories: List<CategoryItem>,
    browseCategory: CategoryItem?,
    browseItems: List<MediaItem>,
    browseLoading: Boolean,
    strings: UiStrings,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onOpenCategory: (CategoryItem?) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onQuickPlay: (MediaItem) -> Unit
) {
    val colors = RControlTheme.colors
    val results = when (filter) {
        SearchFilter.ALL -> response.live + response.movies + response.series
        SearchFilter.LIVE -> response.live
        SearchFilter.MOVIES -> response.movies
        SearchFilter.SERIES -> response.series
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (query.trim().length >= 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == SearchFilter.ALL,
                    onClick = { onFilterChange(SearchFilter.ALL) },
                    label = { Text(strings.filterAll) }
                )
                FilterChip(
                    selected = filter == SearchFilter.LIVE,
                    onClick = { onFilterChange(SearchFilter.LIVE) },
                    label = { Text("${strings.liveTv} (${response.live.size})") }
                )
                FilterChip(
                    selected = filter == SearchFilter.MOVIES,
                    onClick = { onFilterChange(SearchFilter.MOVIES) },
                    label = { Text("${strings.movies} (${response.movies.size})") }
                )
                FilterChip(
                    selected = filter == SearchFilter.SERIES,
                    onClick = { onFilterChange(SearchFilter.SERIES) },
                    label = { Text("${strings.series} (${response.series.size})") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent)
                }
                results.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.searchNoResults, color = colors.textMuted, fontSize = 14.sp)
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { "${it.kind}_${it.id}" }) { item ->
                        MediaResultCard(
                            item = item,
                            onCardClick = { onOpenDetail(item) },
                            onPlayClick = { onQuickPlay(item) }
                        )
                    }
                }
            }
        } else if (browseCategory != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onOpenCategory(null) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.backToCategories)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = browseCategory.group,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (browseLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(browseItems, key = { "b_${it.id}" }) { item ->
                        MediaResultCard(
                            item = item,
                            onCardClick = { onOpenDetail(item) },
                            onPlayClick = { onQuickPlay(item) }
                        )
                    }
                }
            }
        } else {
            Text(
                text = strings.movieCategoriesTitle,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (movieCategories.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.searchEmptyHint, color = colors.textMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(movieCategories, key = { it.group }) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.surfaceBorder, RoundedCornerShape(14.dp))
                                .clickable { onOpenCategory(cat) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = cat.group,
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (cat.count > 0) {
                                Text(
                                    text = cat.count.toString(),
                                    color = colors.textMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaResultCard(
    item: MediaItem,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val colors = RControlTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onCardClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.poster.isNotBlank()) {
            AsyncImage(
                model = item.poster,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceElevated)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.kind == "l") Icons.Rounded.LiveTv else Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = colors.textMuted
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (item.year > 0) "${item.title} (${item.year})" else item.title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(
                item.group.takeIf { it.isNotBlank() },
                item.quality.takeIf { it.isNotBlank() },
                if (item.rating > 0.0) "★ ${"%.1f".format(item.rating)}" else null,
                item.nowPlaying.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = meta,
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.success.copy(alpha = 0.16f))
                .clickable(onClick = onPlayClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = colors.success,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailSheet(
    item: MediaItem,
    info: TitleInfo?,
    episodes: List<EpisodeItem>,
    loading: Boolean,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onPlay: (Int, Int) -> Unit,
    onToggleFav: () -> Unit
) {
    val colors = RControlTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val backdrop = info?.backdrop?.takeIf { it.isNotBlank() } ?: item.poster
            if (backdrop.isNotBlank()) {
                AsyncImage(
                    model = backdrop,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                )
            }

            Text(
                text = info?.title?.takeIf { it.isNotBlank() } ?: item.title,
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            // Metadata chips row (year, rating, runtime, quality)
            val year = info?.year?.takeIf { it > 0 } ?: item.year
            val rating = info?.rating?.takeIf { it > 0.0 } ?: item.rating
            val runtime = info?.runtimeMin ?: 0

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (year > 0) MetaPill(year.toString())
                if (rating > 0.0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.warning.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("%.1f".format(rating), color = colors.warning, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (runtime > 0) MetaPill("$runtime ${strings.minutesShort}")
                if (item.quality.isNotBlank()) MetaPill(item.quality)
                info?.genres?.forEach { g -> MetaPill(g) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onPlay(info?.season ?: 0, info?.episode ?: 0) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.playOnTv)
                }
                OutlinedIconButton(onClick = onToggleFav) {
                    Icon(
                        imageVector = if (item.isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = strings.favorite,
                        tint = if (item.isFav) colors.danger else colors.textSecondary
                    )
                }
            }

            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(28.dp))
                }
            } else {
                Text(
                    text = strings.overviewTitle,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = info?.overview?.takeIf { it.isNotBlank() } ?: strings.noOverview,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                if (episodes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${strings.episodesTitle} (${episodes.size})",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    episodes.take(40).forEach { ep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceElevated)
                                .clickable { onPlay(ep.season, ep.episode) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "S${ep.season}E${ep.episode}",
                                color = colors.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = ep.title,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MetaPill(text: String) {
    val colors = RControlTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = colors.textSecondary,
            fontSize = 12.sp
        )
    }
}
