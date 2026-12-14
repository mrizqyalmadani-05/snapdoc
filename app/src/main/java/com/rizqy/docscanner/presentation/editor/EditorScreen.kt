package com.rizqy.docscanner.presentation.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.rizqy.docscanner.R
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.Quad
import com.rizqy.docscanner.domain.util.SignatureLayout
import com.rizqy.docscanner.domain.util.SignaturePlacement
import com.rizqy.docscanner.presentation.components.PerspectiveEditor
import com.rizqy.docscanner.presentation.components.SignatureDialog
import com.rizqy.docscanner.presentation.components.SignaturePlacementDialog
import com.rizqy.docscanner.presentation.components.clampPlacement
import com.rizqy.docscanner.presentation.components.defaultQuad
import com.rizqy.docscanner.presentation.components.toOffsets
import com.rizqy.docscanner.presentation.components.toQuad
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    onAddPage: () -> Unit,
    onSaved: (Long) -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val document by viewModel.document.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSaveSheet by remember { mutableStateOf(false) }
    var cropPage by remember { mutableStateOf<DocumentPage?>(null) }
    var signPage by remember { mutableStateOf<DocumentPage?>(null) }
    var movePage by remember { mutableStateOf<DocumentPage?>(null) }

    val pages = document?.pages.orEmpty()
    val leaveEditor = {
        viewModel.discardDraftIfNeeded()
        onBack()
    }

    BackHandler(onBack = leaveEditor)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Saved -> onSaved(event.documentId)
            }
        }
    }

    val validationMessage = state.validationError?.let { error ->
        when (error) {
            EditorValidationError.EMPTY_TITLE -> stringResource(R.string.save_error_empty)
            EditorValidationError.NO_PAGES -> stringResource(R.string.save_error_no_pages)
        }
    }
    val failureMessage = stringResource(R.string.common_error)

    LaunchedEffect(state.validationError) {
        if (validationMessage != null) {
            snackbarHostState.showSnackbar(validationMessage)
            viewModel.clearValidationError()
        }
    }
    LaunchedEffect(state.failed) {
        if (state.failed) {
            snackbarHostState.showSnackbar(failureMessage)
            viewModel.clearFailure()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.editor_title)) },
                navigationIcon = {
                    IconButton(onClick = leaveEditor) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showSaveSheet = true },
                        enabled = pages.isNotEmpty() && !state.isSaving,
                    ) {
                        Text(stringResource(R.string.editor_save))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            when {
                document == null -> Unit
                pages.isEmpty() -> EmptyEditor(onAddPage = onAddPage)
                else -> {
                    val pagerState = rememberPagerState(pageCount = { pages.size })
                    val currentPage = pagerState.currentPage.coerceIn(0, pages.lastIndex)
                    val version = document?.updatedAt ?: 0L
                    val hasSignature = remember(version, pages[currentPage].id) {
                        viewModel.pageHasSignature(pages[currentPage].id)
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f),
                        ) { index ->
                            PagePreview(
                                path = pages[index].processedPath,
                                versionKey = version,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.editor_page_of,
                                currentPage + 1,
                                pages.size,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 8.dp),
                        )
                        EditorControls(
                            page = pages[currentPage],
                            hasSignature = hasSignature,
                            onRotate = { viewModel.rotate(currentPage) },
                            onCrop = { cropPage = pages[currentPage] },
                            onFilter = { filter -> viewModel.setFilter(currentPage, filter) },
                            onDelete = { viewModel.deletePage(currentPage) },
                            onAddPage = onAddPage,
                            onSign = { signPage = pages[currentPage] },
                            onRemoveSignature = { viewModel.removeSignature(currentPage) },
                            onMoveSignature = { movePage = pages[currentPage] },
                        )
                    }

                    if (state.isProcessing || state.isSaving) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = stringResource(
                                        if (state.isSaving) R.string.editor_saving
                                        else R.string.editor_applying,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveSheet) {
        SaveDocumentSheet(
            initialTitle = document?.title.orEmpty(),
            defaultFormat = state.defaultFormat,
            onDismiss = { showSaveSheet = false },
            onSave = { title, format ->
                showSaveSheet = false
                viewModel.save(title, format)
            },
        )
    }

    cropPage?.let { page ->
        val index = pages.indexOfFirst { it.id == page.id }
        CropDialog(
            page = page,
            loadPreview = { path -> viewModel.loadPreview(path) },
            onDismiss = { cropPage = null },
            onApply = { quad ->
                if (index >= 0) viewModel.applyCorners(index, quad)
                cropPage = null
            },
        )
    }

    signPage?.let { page ->
        val index = pages.indexOfFirst { it.id == page.id }
        SignatureDialog(
            onDismiss = { signPage = null },
            onConfirm = { drawing ->
                if (index >= 0) viewModel.signPage(index, drawing)
                signPage = null
            },
        )
    }

    movePage?.let { page ->
        val index = pages.indexOfFirst { it.id == page.id }
        SignaturePlacementSheet(
            page = page,
            initial = viewModel.signaturePlacement(page.id),
            loadPage = { viewModel.loadUnsignedPreview(page) },
            loadSignature = { viewModel.loadSignature(page.id) },
            onDismiss = { movePage = null },
            onSave = { placement ->
                if (index >= 0) viewModel.moveSignature(index, placement)
                movePage = null
            },
        )
    }
}

/**
 * Loads the clean page and the stored drawing, then shows the placement editor.
 * When no placement was saved yet, the signature is seeded at the bottom-right
 * corner so the dialog opens exactly where the page currently shows it.
 */
@Composable
private fun SignaturePlacementSheet(
    page: DocumentPage,
    initial: SignaturePlacement?,
    loadPage: suspend () -> Bitmap?,
    loadSignature: suspend () -> Bitmap?,
    onDismiss: () -> Unit,
    onSave: (SignaturePlacement) -> Unit,
) {
    var pageBitmap by remember(page.id) { mutableStateOf<Bitmap?>(null) }
    var signatureBitmap by remember(page.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(page.id) {
        pageBitmap = loadPage()
        signatureBitmap = loadSignature()
    }

    val readyPage = pageBitmap
    val readySignature = signatureBitmap
    if (readyPage == null || readySignature == null) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }
        return
    }

    val placement = initial ?: remember(readyPage, readySignature) {
        val aspect = readyPage.width.toFloat() / readyPage.height.toFloat()
        val signatureAspect =
            readySignature.width.toFloat() / readySignature.height.toFloat()
        clampPlacement(
            SignaturePlacement(
                leftFraction = 1f - SignatureLayout.MARGIN_FRACTION -
                    SignatureLayout.WIDTH_FRACTION,
                topFraction = 1f - SignatureLayout.MARGIN_FRACTION -
                    (SignatureLayout.WIDTH_FRACTION / signatureAspect) * aspect,
                widthFraction = SignatureLayout.WIDTH_FRACTION,
            ),
            pageAspect = aspect,
            signatureAspect = signatureAspect,
        )
    }

    SignaturePlacementDialog(
        pageBitmap = readyPage,
        signatureBitmap = readySignature,
        initial = placement,
        onDismiss = onDismiss,
        onSave = onSave,
    )
}

@Composable
private fun PagePreview(path: String, versionKey: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val request = remember(path, versionKey) {
        ImageRequest.Builder(context)
            .data(File(path))
            .memoryCacheKey("$path#$versionKey")
            .diskCachePolicy(CachePolicy.DISABLED)
            .crossfade(false)
            .build()
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 4.dp,
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun EditorControls(
    page: DocumentPage,
    hasSignature: Boolean,
    onRotate: () -> Unit,
    onCrop: () -> Unit,
    onFilter: (FilterType) -> Unit,
    onDelete: () -> Unit,
    onAddPage: () -> Unit,
    onSign: () -> Unit,
    onRemoveSignature: () -> Unit,
    onMoveSignature: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.editor_filters),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterType.entries.forEach { filter ->
                FilterChip(
                    selected = page.filter == filter,
                    onClick = { onFilter(filter) },
                    label = { Text(filterLabel(filter)) },
                )
            }
        }
        if (hasSignature) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onMoveSignature) {
                    Text(stringResource(R.string.editor_move_signature))
                }
                TextButton(onClick = onRemoveSignature) {
                    Text(stringResource(R.string.editor_remove_signature))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onRotate) {
                Icon(
                    painter = painterResource(R.drawable.ic_rotate),
                    contentDescription = stringResource(R.string.editor_rotate),
                )
            }
            IconButton(onClick = onCrop) {
                Icon(
                    painter = painterResource(R.drawable.ic_crop),
                    contentDescription = stringResource(R.string.editor_crop),
                )
            }
            IconButton(onClick = onSign) {
                Icon(
                    painter = painterResource(R.drawable.ic_signature),
                    contentDescription = stringResource(R.string.editor_signature),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.editor_delete_page),
                )
            }
            IconButton(onClick = onAddPage) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.editor_add_page),
                )
            }
        }
    }
}

@Composable
private fun EmptyEditor(onAddPage: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.editor_empty_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.editor_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAddPage) { Text(stringResource(R.string.editor_add_page)) }
    }
}

@Composable
fun filterLabel(filter: FilterType): String = stringResource(
    when (filter) {
        FilterType.COLOR -> R.string.filter_color
        FilterType.GRAYSCALE -> R.string.filter_grayscale
        FilterType.BLACK_AND_WHITE -> R.string.filter_bw
        FilterType.ENHANCED -> R.string.filter_enhanced
    },
)

@Composable
private fun CropDialog(
    page: DocumentPage,
    loadPreview: suspend (String) -> Bitmap?,
    onDismiss: () -> Unit,
    onApply: (Quad) -> Unit,
) {
    var bitmap by remember(page.id) { mutableStateOf<Bitmap?>(null) }
    var corners by remember(page.id) {
        mutableStateOf((page.corners ?: Quad.FULL).toOffsets())
    }

    LaunchedEffect(page.id) {
        bitmap = loadPreview(page.originalPath)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.scan_corner_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.scan_corner_hint),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                )
                val preview = bitmap
                if (preview != null) {
                    PerspectiveEditor(
                        bitmap = preview.asImageBitmap(),
                        corners = corners,
                        onCornersChange = { corners = it },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    )
                } else {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { corners = defaultQuad().toOffsets() }) {
                        Text(stringResource(R.string.scan_corner_reset), color = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel), color = Color.White)
                    }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = { onApply(corners.toQuad()) }) {
                        Text(stringResource(R.string.action_confirm))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveDocumentSheet(
    initialTitle: String,
    defaultFormat: ExportFormat,
    onDismiss: () -> Unit,
    onSave: (String, ExportFormat) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initialTitle) }
    var format by remember { mutableStateOf(defaultFormat) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.save_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.save_name_label)) },
                singleLine = true,
                keyboardActions = KeyboardActions(onDone = { onSave(title, format) }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.save_format),
                style = MaterialTheme.typography.labelLarge,
            )
            FormatOption(
                label = stringResource(R.string.save_format_pdf),
                selected = format == ExportFormat.PDF,
                onClick = { format = ExportFormat.PDF },
            )
            FormatOption(
                label = stringResource(R.string.save_format_jpg),
                selected = format == ExportFormat.JPG,
                onClick = { format = ExportFormat.JPG },
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSave(title, format) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.save_action))
            }
        }
    }
}

@Composable
private fun FormatOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
