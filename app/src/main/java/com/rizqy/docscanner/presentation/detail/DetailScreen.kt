package com.rizqy.docscanner.presentation.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.rizqy.docscanner.R
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.util.FileNames
import com.rizqy.docscanner.presentation.home.RenameDialog
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onEdit: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val document by viewModel.document.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showShareFormat by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val pdfFileName = remember(document?.title) {
        FileNames.sanitize(document?.title.orEmpty(), "document") + ".pdf"
    }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                DetailEvent.Deleted -> onDeleted()
            }
        }
    }

    val shareMime = state.shareMime
    val shareErrorText = stringResource(R.string.detail_share_error)
    LaunchedEffect(state.shareUris) {
        val uris = state.shareUris ?: return@LaunchedEffect
        if (uris.isEmpty()) {
            viewModel.consumeShare()
            return@LaunchedEffect
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = shareMime
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = shareMime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(intent, null))
        } catch (_: ActivityNotFoundException) {
            snackbarHostState.showSnackbar(shareErrorText)
        }
        viewModel.consumeShare()
    }

    val messageText = state.message?.let { message ->
        when (message) {
            DetailMessage.SHARE_FAILED -> stringResource(R.string.detail_share_error)
            DetailMessage.EXPORT_DONE -> stringResource(R.string.detail_export_done)
            DetailMessage.OCR_EMPTY -> stringResource(R.string.detail_ocr_empty)
            DetailMessage.GENERIC_FAILURE -> stringResource(R.string.common_error)
        }
    }
    LaunchedEffect(state.message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = document?.title.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showShareFormat = true },
                        enabled = !state.isBusy && document != null,
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = stringResource(R.string.detail_share),
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_rename)) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showRename = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_ocr)) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.extractText()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_export)) },
                                onClick = {
                                    menuOpen = false
                                    exportLauncher.launch(pdfFileName)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_delete)) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showDelete = true
                                },
                            )
                        }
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
            val pages = document?.pages.orEmpty()
            val version = document?.updatedAt ?: 0L
            if (pages.isEmpty()) {
                Text(
                    text = stringResource(R.string.common_loading),
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                val pagerState = rememberPagerState(pageCount = { pages.size })
                Column(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f),
                    ) { index ->
                        val request = remember(pages[index].processedPath, version) {
                            ImageRequest.Builder(context)
                                .data(File(pages[index].processedPath))
                                .memoryCacheKey("${pages[index].processedPath}#$version")
                                .diskCachePolicy(CachePolicy.DISABLED)
                                .build()
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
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
                    Text(
                        text = stringResource(
                            R.string.editor_page_of,
                            pagerState.currentPage + 1,
                            pages.size,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 12.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(onClick = onEdit) {
                            Text(stringResource(R.string.editor_title))
                        }
                    }
                }
            }

            if (state.isBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.detail_exporting))
                    }
                }
            }
        }
    }

    if (showShareFormat) {
        AlertDialog(
            onDismissRequest = { showShareFormat = false },
            title = { Text(stringResource(R.string.detail_share_as)) },
            text = {
                Column {
                    ShareFormatRow(
                        label = stringResource(R.string.save_format_pdf),
                        onClick = {
                            showShareFormat = false
                            viewModel.share(ExportFormat.PDF)
                        },
                    )
                    ShareFormatRow(
                        label = stringResource(R.string.save_format_jpg),
                        onClick = {
                            showShareFormat = false
                            viewModel.share(ExportFormat.JPG)
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showShareFormat = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showRename) {
        RenameDialog(
            initialTitle = document?.title.orEmpty(),
            onDismiss = { showRename = false },
            onConfirm = { title ->
                viewModel.rename(title)
                showRename = false
            },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.home_delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.home_delete_confirm_body,
                        document?.title.orEmpty(),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        viewModel.delete()
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    state.ocrText?.let { text ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissOcr() },
            title = { Text(stringResource(R.string.detail_ocr_title)) },
            text = {
                Text(
                    text = text,
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissOcr() }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
}

@Composable
private fun ShareFormatRow(label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
