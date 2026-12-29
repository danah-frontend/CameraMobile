package com.mdxam.cameramobile.presentation.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.entity.MediaType
import com.mdxam.cameramobile.presentation.screens.gallery.components.GalleryEmptyContent
import com.mdxam.cameramobile.presentation.ui.theme.CameraMobileTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun GalleryScreen(
    modifier: Modifier = Modifier,
    viewModel: GalleryViewModel = hiltViewModel(),
    onBackClick: () -> Unit,
    onMediaClick: (String) -> Unit
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val opening = remember { mutableStateOf(false) }
    val missingMessage = stringResource(R.string.error_media_not_found)
    val errorMessage = stringResource(R.string.gallery_open_error)

    fun openMedia(uri: String) {
        if (opening.value || owner.lifecycle.currentState != Lifecycle.State.RESUMED) return
        opening.value = true
        scope.launch {
            val result = try {
                viewModel.checkMedia(uri)
            } finally {
                opening.value = false
            }
            if (owner.lifecycle.currentState != Lifecycle.State.RESUMED) return@launch
            snackbar.currentSnackbarData?.dismiss()
            when (result) {
                MediaAvailability.AVAILABLE -> onMediaClick(uri)
                MediaAvailability.MISSING -> snackbar.showSnackbar(missingMessage)
                MediaAvailability.ERROR -> snackbar.showSnackbar(errorMessage)
            }
        }
    }

    GalleryLayout(
        state = state,
        onBackClick = onBackClick,
        onMediaClick = ::openMedia,
        onRetry = { viewModel.processCommand(GalleryCommand.Retry) },
        snackbar = snackbar,
        modifier = modifier
    )
}

@Composable
private fun GalleryLayout(
    state: GalleryScreenState,
    onBackClick: () -> Unit,
    onMediaClick: (String) -> Unit,
    onRetry: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.gallery_title),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.back_row),
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                is GalleryScreenState.Content -> GalleryContent(
                    mediaFilesByDate = state.mediaFilesByDate,
                    onMediaClick = onMediaClick,
                    modifier = Modifier.fillMaxSize()
                )

                GalleryScreenState.Empty -> GalleryEmptyContent(onCameraClick = onBackClick)

                GalleryScreenState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.error_gallery_loading),
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onRetry) {
                            Text(text = stringResource(R.string.common_retry), fontSize = 16.sp)
                        }
                    }
                }

                GalleryScreenState.Loading -> CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
