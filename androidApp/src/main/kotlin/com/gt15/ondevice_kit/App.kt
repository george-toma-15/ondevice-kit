package com.gt15.ondevice_kit

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private enum class Screen { Model, Summarizer, ImageDescription }

@Composable
fun App(
    uiState: MainUiState,
    onDownloadModel: () -> Unit,
    onRetry: () -> Unit,
    onSummarize: (String) -> Unit,
    onDescribeImage: (Uri) -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(Screen.Model) }
    BackHandler(enabled = screen != Screen.Model) { screen = Screen.Model }

    MaterialTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primaryContainer)
                .safeContentPadding()
                .fillMaxSize(),
        ) {
            when (screen) {
                Screen.Model -> ModelScreen(
                    uiState = uiState,
                    onDownloadModel = onDownloadModel,
                    onRetry = onRetry,
                    onOpenSummarizer = { screen = Screen.Summarizer },
                    onOpenImageDescription = { screen = Screen.ImageDescription },
                )
                Screen.Summarizer -> SummarizerScreen(
                    uiState = uiState,
                    onSummarize = onSummarize,
                    onBack = { screen = Screen.Model },
                )
                Screen.ImageDescription -> ImageDescriptionScreen(
                    uiState = uiState,
                    onDescribeImage = onDescribeImage,
                    onBack = { screen = Screen.Model },
                )
            }
        }
    }
}

/** Model status and download. Opens the features once the model is ready. */
@Composable
internal fun ModelScreen(
    uiState: MainUiState,
    onDownloadModel: () -> Unit,
    onRetry: () -> Unit,
    onOpenSummarizer: () -> Unit,
    onOpenImageDescription: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val status = uiState.status
        Text("Status: ${status ?: "Checking…"}")

        if (status == ModelStatus.Downloadable) {
            Button(onClick = onDownloadModel) {
                Text("Download model")
            }
        }

        uiState.downloadedBytes?.let { bytes ->
            Text("Downloaded: $bytes")
        }

        uiState.error?.let { error ->
            Text("Error: $error", color = MaterialTheme.colorScheme.error)
        }

        if (uiState.canRetry) {
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }

        if (status == ModelStatus.Ready) {
            Button(onClick = onOpenSummarizer) {
                Text("Summarize text")
            }
            Button(onClick = onOpenImageDescription) {
                Text("Describe image")
            }
        }
    }
}

@Composable
internal fun ImageDescriptionScreen(
    uiState: MainUiState,
    onDescribeImage: (Uri) -> Unit,
    onBack: () -> Unit,
) {
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onDescribeImage)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            when {
                uiState.isDescribingImage -> Text("Describing…")
                uiState.imageDescription != null -> Text(uiState.imageDescription)
            }
            uiState.imageError?.let { error ->
                Text("Error: $error", color = MaterialTheme.colorScheme.error)
            }
        }

        Button(
            onClick = { pickImage.launch(arrayOf("image/*")) },
            enabled = !uiState.isDescribingImage,
            modifier = Modifier.fillMaxWidth().padding(8.dp),
        ) {
            Text("Choose image")
        }
    }
}

/** Text input at the bottom, the summary above it. */
@Composable
internal fun SummarizerScreen(
    uiState: MainUiState,
    onSummarize: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            when {
                uiState.isSummarizing -> Text("Summarizing…")
                uiState.summary != null -> Text(uiState.summary)
            }
            uiState.summaryError?.let { error ->
                Text("Error: $error", color = MaterialTheme.colorScheme.error)
            }
        }

        SummarizeInput(enabled = !uiState.isSummarizing, onSummarize = onSummarize)
    }
}

@Composable
private fun SummarizeInput(enabled: Boolean, onSummarize: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Text to summarize") },
            maxLines = 5,
        )
        Button(onClick = { onSummarize(text) }, enabled = enabled && text.isNotBlank()) {
            Text("Submit")
        }
    }
}
