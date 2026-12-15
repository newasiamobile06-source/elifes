package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Post
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.repository.ModerationRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val moderationRepo: ModerationRepository,
    private val adminUid: String
) : ViewModel() {

    private val _adminMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val adminMessages = _adminMessages.asSharedFlow()

    val allUsers: StateFlow<UiState<List<UserProfile>>> =
        moderationRepo.observeAllUsersForAdmin()
            .toUiState("Failed to load users")

    val allPosts: StateFlow<UiState<List<Post>>> =
        moderationRepo.observeAllPostsForAdmin()
            .toUiState("Failed to load posts")

    val allReports: StateFlow<UiState<List<SafetyReport>>> =
        moderationRepo.observeAllReportsForAdmin()
            .toUiState("Failed to load reports")

    fun updateUserStatus(userId: String, newStatus: String) {
        viewModelScope.launch {
            moderationRepo.adminUpdateUserStatus(userId, newStatus)
                .onSuccess { _adminMessages.tryEmit("Account status set to $newStatus") }
                .onFailure { _adminMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to update account")) }
        }
    }

    fun updatePostStatus(postId: String, newStatus: String) {
        viewModelScope.launch {
            moderationRepo.adminUpdatePostStatus(postId, newStatus)
                .onSuccess { _adminMessages.tryEmit("Post marked as $newStatus") }
                .onFailure { _adminMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to update post")) }
        }
    }

    fun resolveReport(reportId: String, newStatus: String) {
        viewModelScope.launch {
            moderationRepo.adminResolveReport(reportId, adminUid, newStatus)
                .onSuccess { _adminMessages.tryEmit("Report $newStatus") }
                .onFailure { _adminMessages.tryEmit(friendlyFirestoreMessage(it, "Failed to resolve report")) }
        }
    }

    private fun <T> Flow<T>.toUiState(fallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("AdminVM", fallback, root)
                emit(UiState.Error(friendlyFirestoreMessage(root, fallback)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
}
