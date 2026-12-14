package com.rizqy.docscanner.presentation.scan

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rizqy.docscanner.R
import com.rizqy.docscanner.domain.model.Quad
import com.rizqy.docscanner.presentation.components.PerspectiveEditor
import com.rizqy.docscanner.presentation.components.defaultQuad
import com.rizqy.docscanner.presentation.components.toOffsets
import com.rizqy.docscanner.presentation.components.toQuad
import com.rizqy.docscanner.presentation.util.findActivity
@Composable
fun ScanScreen(
    onBack: () -> Unit,
    onFinished: (Long) -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var showPermissionSettings by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        showPermissionSettings = !granted
    }

    val autoScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.onAutoScanResult(data)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importFromGallery(uris)
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ScanEvent.OpenEditor -> onFinished(event.documentId)
            }
        }
    }

    val errorMessage = state.error?.let { error ->
        when (error) {
            ScanError.AUTO_SCAN_FAILED -> stringResource(R.string.scan_auto_failed)
            ScanError.AUTO_SCAN_UNAVAILABLE -> stringResource(R.string.scan_auto_unavailable)
            ScanError.CAPTURE_FAILED -> stringResource(R.string.scan_camera_error)
            ScanError.IMPORT_FAILED -> stringResource(R.string.scan_import_failed)
            ScanError.EMPTY_DOCUMENT -> stringResource(R.string.save_error_no_pages)
        }
    }

    LaunchedEffect(state.error) {
        if (errorMessage != null) {
            snackbarHostState.showSnackbar(errorMessage)
            viewModel.clearError()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val bitmap = preview
        val leaveScan = {
            viewModel.discardDraft()
            onBack()
        }
        BackHandler {
            if (bitmap != null) viewModel.cancelCornerAdjust() else leaveScan()
        }
        when {
            bitmap != null -> CornerAdjustContent(
                bitmap = bitmap,
                onCancel = { viewModel.cancelCornerAdjust() },
                onApply = { corners -> viewModel.confirmCorners(corners) },
            )

            !hasPermission -> PermissionContent(
                showSettings = showPermissionSettings,
                onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onImportGallery = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onOpenSettings = {
                    val activity = context.findActivity()
                    val intent = Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", context.packageName, null),
                    )
                    activity?.startActivity(intent)
                },
                onBack = leaveScan,
            )

            else -> CameraContent(
                pageCount = state.pageCount,
                autoAvailable = state.autoAvailable,
                isProcessing = state.isProcessing,
                onBack = leaveScan,
                onFinish = { viewModel.finish() },
                onAutoScan = {
                    val activity = context.findActivity()
                    if (activity != null) {
                        viewModel.startAutoScan(activity) { sender ->
                            autoScannerLauncher.launch(
                                IntentSenderRequest.Builder(sender).build(),
                            )
                        }
                    }
                },
                onImportGallery = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                newCaptureFile = { viewModel.newCaptureFile() },
                onCaptured = { file -> viewModel.onCaptureSaved(file) },
                onCaptureFailed = { viewModel.onCaptureFailed() },
            )
        }

        if (state.isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.scan_processing),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    }
}

@Composable
private fun CameraContent(
    pageCount: Int,
    autoAvailable: Boolean,
    isProcessing: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onAutoScan: () -> Unit,
    onImportGallery: () -> Unit,
    newCaptureFile: () -> java.io.File,
    onCaptured: (java.io.File) -> Unit,
    onCaptureFailed: () -> Unit,
) {
    val context = LocalContext.current
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    var flashOn by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }

    LaunchedEffect(flashOn) {
        runCatching {
            imageCapture.flashMode =
                if (flashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        }
    }

    val captureLabel = stringResource(R.string.scan_capture)
    val takePicture = {
        if (!isCapturing) {
            isCapturing = true
            val file = newCaptureFile()
            val options = ImageCapture.OutputFileOptions.Builder(file).build()
            imageCapture.takePicture(
                options,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        isCapturing = false
                        onCaptured(file)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        isCapturing = false
                        onCaptureFailed()
                    }
                },
            )
        }
        Unit
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CameraPane(
            imageCapture = imageCapture,
            onError = onCaptureFailed,
            modifier = Modifier.fillMaxSize(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
            Spacer(Modifier.weight(1f))
            if (autoAvailable) {
                FilledTonalButton(onClick = onAutoScan, enabled = !isProcessing) {
                    Text(stringResource(R.string.scan_auto))
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .systemBarsPadding()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.scan_pages_scanned, pageCount),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { flashOn = !flashOn }) {
                    Icon(
                        painter = painterResource(
                            if (flashOn) R.drawable.ic_flash_on else R.drawable.ic_flash_off,
                        ),
                        contentDescription = stringResource(
                            if (flashOn) R.string.scan_flash_off else R.string.scan_flash_on,
                        ),
                        tint = Color.White,
                    )
                }

                IconButton(onClick = onImportGallery) {
                    Icon(
                        painter = painterResource(R.drawable.ic_gallery),
                        contentDescription = stringResource(R.string.scan_import),
                        tint = Color.White,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .semantics { contentDescription = captureLabel },
                ) {
                    Surface(
                        onClick = { takePicture() },
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape,
                        color = Color.White,
                        enabled = !isCapturing,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE3E8EE)),
                            )
                        }
                    }
                }

                Button(onClick = onFinish, enabled = pageCount > 0) {
                    Text(stringResource(R.string.scan_done))
                }
            }
        }
    }
}

@Composable
private fun CornerAdjustContent(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onApply: (Quad) -> Unit,
) {
    var corners by remember(bitmap) { mutableStateOf(defaultQuad().toOffsets()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.scan_corner_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.scan_corner_hint),
            color = Color.White.copy(alpha = 0.75f),
            style = MaterialTheme.typography.bodySmall,
        )
        PerspectiveEditor(
            bitmap = bitmap.asImageBitmap(),
            corners = corners,
            onCornersChange = { corners = it },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { corners = defaultQuad().toOffsets() }) {
                Text(stringResource(R.string.scan_corner_reset), color = Color.White)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.scan_corner_cancel), color = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onApply(corners.toQuad()) }) {
                Text(stringResource(R.string.scan_corner_apply))
            }
        }
    }
}

@Composable
private fun PermissionContent(
    showSettings: Boolean,
    onRequest: () -> Unit,
    onImportGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.scan_permission_title),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.scan_permission_body),
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = if (showSettings) onOpenSettings else onRequest) {
            Text(
                stringResource(
                    if (showSettings) R.string.scan_permission_settings
                    else R.string.scan_permission_grant,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onImportGallery) {
            Text(stringResource(R.string.scan_import), color = Color.White)
        }
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.action_back), color = Color.White)
        }
    }
}
