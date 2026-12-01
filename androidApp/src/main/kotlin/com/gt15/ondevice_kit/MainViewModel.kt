package com.gt15.ondevice_kit

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class MainUiState(
    val status: ModelStatus? = null,
    val downloadedBytes: Long? = null,
    val error: String? = null,
    val canRetry: Boolean = false,
    val summary: String? = null,
    val isSummarizing: Boolean = false,
    val summaryError: String? = null,
    val imageDescription: String? = null,
    val isDescribingImage: Boolean = false,
    val imageError: String? = null,
)

class MainViewModel(
    private val kit: OndeviceKit,
    private val contentResolver: ContentResolver,
) : ViewModel() {
    val uiState: StateFlow<MainUiState>
        field = MutableStateFlow(MainUiState())

    init {
        viewModelScope.launch { refreshStatus() }
    }

    fun downloadModel() = viewModelScope.launch {
        uiState.update { it.copy(status = ModelStatus.Downloading, error = null, canRetry = false) }
        try {
            kit.downloadModel { bytes -> uiState.update { it.copy(downloadedBytes = bytes) } }
        } catch (e: OndeviceKitException) {
            uiState.update { it.copy(error = e.message ?: "Download failed", canRetry = e.isRetryable) }
            return@launch
        }
        refreshStatus()
    }

    fun retry() = viewModelScope.launch { refreshStatus() }

    fun summarize(text: String) = viewModelScope.launch {
        uiState.update { it.copy(isSummarizing = true, summary = null, summaryError = null) }
        try {
            val summary = kit.summarize(text)
            uiState.update { it.copy(summary = summary) }
        } catch (e: OndeviceKitException) {
            uiState.update { it.copy(summaryError = e.message ?: "Summarization failed") }
        } finally {
            uiState.update { it.copy(isSummarizing = false) }
        }
    }

    fun describeImage(uri: Uri) = viewModelScope.launch {
        uiState.update { it.copy(isDescribingImage = true, imageDescription = null, imageError = null) }
        try {
            val image = withContext(Dispatchers.IO) {
                contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } ?: throw IOException("Couldn't open the selected file")
            val description = kit.describeImage(image)
            uiState.update { it.copy(imageDescription = description) }
        } catch (e: OndeviceKitException) {
            uiState.update { it.copy(imageError = e.message ?: "Image description failed") }
        } catch (e: IOException) {
            uiState.update { it.copy(imageError = e.message ?: "Couldn't read the image") }
        } finally {
            uiState.update { it.copy(isDescribingImage = false) }
        }
    }

    private suspend fun refreshStatus() {
        uiState.update { it.copy(status = null, error = null, canRetry = false) }
        try {
            val status = kit.getModelStatus()
            uiState.update { it.copy(status = status) }
        } catch (e: OndeviceKitException) {
            uiState.update {
                it.copy(status = ModelStatus.Unavailable, error = e.message ?: "Status check failed", canRetry = e.isRetryable)
            }
        }
    }
}
