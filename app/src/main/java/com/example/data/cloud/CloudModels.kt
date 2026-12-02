package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProjectEditorType {
    PHOTO,
    BANNER,
    TEXT,
    BACKGROUND,
    COLOR;

    companion object {
        fun fromRaw(raw: String?): ProjectEditorType =
            entries.firstOrNull { it.name == raw } ?: BANNER
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val preferredFormat: String = "PNG",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val editorType: String = ProjectEditorType.BANNER.name,
    val canvasWidth: Long = 1080L,
    val canvasHeight: Long = 1080L,
    val accentHex: String = "#2563EB",
    val layerCount: Long = 0L,
    val summaryText: String = "",
    val config: Map<String, Any?> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
