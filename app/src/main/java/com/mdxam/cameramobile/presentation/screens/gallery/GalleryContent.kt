package com.mdxam.cameramobile.presentation.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.presentation.screens.gallery.components.GalleryMediaItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun GalleryContent(
    mediaFilesByDate: Map<LocalDate, List<MediaFile>>,
    onMediaClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("ru"))
    }

    BoxWithConstraints(modifier) {
        // Учитываем реальную ширину окна после системных отступов, в том числе в split-screen.
        val columns = when {
            maxWidth >= 600.dp -> 5
            maxWidth >= 320.dp -> 3
            else -> 2
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            mediaFilesByDate.forEach { (date, files) ->
                item(
                    key = "date-${date.toEpochDay()}",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "date"
                ) {
                    Text(
                        text = date.format(dateFormatter),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 10.dp)
                            .semantics { heading() }
                    )
                }
                items(files, key = { it.uri }, contentType = { it.type }) { media ->
                    GalleryMediaItem(
                        media = media,
                        onClick = { onMediaClick(media.uri) }
                    )
                }
            }
        }
    }
}
