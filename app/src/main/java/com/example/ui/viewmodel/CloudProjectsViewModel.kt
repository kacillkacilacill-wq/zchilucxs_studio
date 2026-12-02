package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudProject
import com.example.data.cloud.CloudProjectRepository
import com.example.data.cloud.ProjectEditorType
import com.example.data.cloud.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudProjectsViewModel(
    private val repository: CloudProjectRepository,
    private val currentUserId: String,
    private val displayName: String,
    private val email: String?
) : ViewModel() {

    val projectsState: StateFlow<UiState<List<CloudProject>>> =
        repository.observeProjects(currentUserId)
            .map<List<CloudProject>, UiState<List<CloudProject>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud projects", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load cloud projects"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(displayName, email)
        }
    }

    suspend fun saveProject(
        existingId: String?,
        title: String,
        editorType: ProjectEditorType,
        canvasWidth: Int,
        canvasHeight: Int,
        accentHex: String,
        layerCount: Int,
        summaryText: String,
        config: Map<String, Any>
    ): Result<String> = repository.saveProject(
        existingId = existingId,
        title = title,
        editorType = editorType,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        accentHex = accentHex,
        layerCount = layerCount,
        summaryText = summaryText,
        config = config
    )

    suspend fun renameProject(projectId: String, newTitle: String): Result<Unit> =
        repository.renameProject(projectId, newTitle)

    suspend fun deleteProject(projectId: String): Result<Unit> =
        repository.deleteProject(projectId)

    private companion object {
        const val TAG = "CloudProjectsVM"
    }
}
