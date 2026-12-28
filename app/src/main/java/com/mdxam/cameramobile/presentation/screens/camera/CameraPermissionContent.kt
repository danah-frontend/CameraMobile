package com.mdxam.cameramobile.presentation.screens.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.presentation.ui.theme.CameraMobileTheme

@Composable
fun CameraPermissionContent(
    permissionDenied: Boolean,
    showSettings: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        // Иконка отсутствия доступа к камере
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.no_camera),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Заголовок
        val titleRes = if (permissionDenied || showSettings) {
            R.string.permission_camera_denied_title
        } else {
            R.string.permission_camera_title
        }

        Text(
            text = stringResource(titleRes),
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Описание
        val descriptionRes = when {
            showSettings ->
                R.string.permission_settings_description

            permissionDenied ->
                R.string.permission_camera_denied_description

            else ->
                R.string.permission_camera_description
        }

        Text(
            text = stringResource(descriptionRes),
            modifier = Modifier.widthIn(max = 320.dp),
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 22.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Кнопка запроса разрешения или открытия настроек
        Button(
            onClick = if (showSettings) {
                onOpenSettings
            } else {
                onRequestPermission
            },
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = CircleShape
        ) {
            Text(
                text = stringResource(
                    if (showSettings) {
                        R.string.permission_open_settings
                    } else {
                        R.string.permission_camera_grant
                    }
                ),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Кнопка открытия галереи
        FilledTonalButton(
            onClick = onOpenGallery,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Text(
                text = stringResource(R.string.gallery_open),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

// Первоначальный запрос разрешения
@Preview(
    name = "Запрос доступа к камере",
    widthDp = 412,
    heightDp = 892,
    showBackground = true
)
@Composable
private fun CameraPermissionContentPreview() {
    CameraMobileTheme {
        CameraPermissionContent(
            permissionDenied = false,
            showSettings = false,
            onRequestPermission = {},
            onOpenSettings = {},
            onOpenGallery = {}
        )
    }
}

// Пользователь отказал в разрешении
@Preview(
    name = "Нет доступа к камере",
    widthDp = 412,
    heightDp = 892,
    showBackground = true
)
@Composable
private fun CameraPermissionDeniedPreview() {
    CameraMobileTheme {
        CameraPermissionContent(
            permissionDenied = true,
            showSettings = false,
            onRequestPermission = {},
            onOpenSettings = {},
            onOpenGallery = {}
        )
    }
}