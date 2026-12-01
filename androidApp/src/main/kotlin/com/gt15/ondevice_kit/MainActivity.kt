package com.gt15.ondevice_kit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            App(
                uiState,
                onDownloadModel = { viewModel.downloadModel() },
                onRetry = { viewModel.retry() },
                onSummarize = { viewModel.summarize(it) },
                onDescribeImage = { viewModel.describeImage(it) },
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App(MainUiState(status = ModelStatus.Ready), onDownloadModel = {}, onRetry = {}, onSummarize = {}, onDescribeImage = {})
}

@Preview
@Composable
fun SummarizerScreenPreview() {
    SummarizerScreen(MainUiState(summary = "A short summary of the submitted text."), onSummarize = {}, onBack = {})
}

@Preview
@Composable
fun ImageDescriptionScreenPreview() {
    ImageDescriptionScreen(
        MainUiState(imageDescription = "A squirrel eating a nut on a rock."),
        onDescribeImage = {},
        onBack = {},
    )
}
