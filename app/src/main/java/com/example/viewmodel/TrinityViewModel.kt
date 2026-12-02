package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferencesStore
import com.example.data.repository.TrinityRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TrinityViewModel(
    private val repository: TrinityRepository = TrinityRepository()
) : ViewModel() {

    private var preferencesStore: ThemePreferencesStore? = null
    private var activePollingJob: Job? = null

    val isSupabaseEnabled: Boolean = repository.isSupabaseEnabled
    val currentUser = repository.currentUser
    val profilesMap = repository.profilesMap
    val conversations = repository.conversations
    val membersMap = repository.membersMap
    val messagesMap = repository.messagesMap
    val aiSettingsMap = repository.aiSettingsMap
    val aiTypingConversations = repository.aiTypingConversations

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _replyingToMessage = MutableStateFlow<Message?>(null)
    val replyingToMessage: StateFlow<Message?> = _replyingToMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun attachContext(context: Context) {
        if (preferencesStore != null) return
        val store = ThemePreferencesStore(context.applicationContext)
        preferencesStore = store
        viewModelScope.launch {
            store.themeMode.collect { mode ->
                _themeMode.value = mode
            }
        }
        viewModelScope.launch {
            store.notificationsEnabled.collect { enabled ->
                _notificationsEnabled.value = enabled
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        viewModelScope.launch {
            preferencesStore?.setThemeMode(mode)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        viewModelScope.launch {
            preferencesStore?.setNotificationsEnabled(enabled)
        }
    }

    fun login(email: String, pass: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.login(email, pass)
            _isLoading.value = false
            if (result.isSuccess) {
                onResult(true)
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Přihlášení selhalo"
                onResult(false)
            }
        }
    }

    fun register(
        email: String,
        pass: String,
        displayName: String,
        onResult: (TrinityRepository.RegisterOutcome?) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.register(email, pass, displayName)
            _isLoading.value = false
            result.onSuccess { outcome ->
                onResult(outcome)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Registrace selhala"
                onResult(null)
            }
        }
    }

    fun logout() {
        stopChatSync()
        _replyingToMessage.value = null
        viewModelScope.launch {
            repository.logout()
        }
    }

    fun checkSession(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val isLoggedIn = repository.checkSession()
            onResult(isLoggedIn)
        }
    }

    fun updateProfile(displayName: String, bio: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.updateProfile(displayName, bio)
            _isLoading.value = false
            result.onSuccess {
                _statusMessage.value = "Profil byl úspěšně aktualizován"
                onComplete(true)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Aktualizace profilu selhala"
                onComplete(false)
            }
        }
    }

    fun openConversation(conversationId: String) {
        repository.markConversationAsRead(conversationId)
        _replyingToMessage.value = null
        stopChatSync()
        viewModelScope.launch {
            repository.loadConversationDetails(conversationId)
        }
        if (repository.isSupabaseEnabled) {
            activePollingJob = viewModelScope.launch {
                while (isActive) {
                    delay(4000)
                    repository.loadConversationDetails(conversationId)
                    repository.loadConversations()
                }
            }
        }
    }

    fun stopChatSync() {
        activePollingJob?.cancel()
        activePollingJob = null
    }

    fun setReplyingTo(message: Message?) {
        _replyingToMessage.value = message
    }

    fun sendMessage(conversationId: String, content: String, replyTo: String? = null) {
        if (content.isBlank()) return
        val replyTargetId = replyTo ?: _replyingToMessage.value?.id
        _replyingToMessage.value = null
        viewModelScope.launch {
            val result = repository.sendMessage(conversationId, content, replyTargetId)
            result.onFailure { err ->
                _errorMessage.value = err.message ?: "Nepodařilo se odeslat zprávu"
            }
        }
    }

    fun createConversation(
        title: String,
        type: String,
        memberIds: List<String>,
        hasAi: Boolean,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.createConversation(title, type, memberIds, hasAi)
            _isLoading.value = false
            result.onSuccess { conv ->
                onDone(conv.id)
            }.onFailure { err ->
                _errorMessage.value = err.message
            }
        }
    }

    fun executeAiAction(
        conversationId: String,
        actionType: String,
        messageContent: String,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.executeAiAction(conversationId, actionType, messageContent)
            result.onSuccess { onResult(it) }
                .onFailure { onResult("Chyba při volání AI: ${it.message}") }
        }
    }

    fun updateAiSettings(conversationId: String, settings: AiSettings) {
        viewModelScope.launch {
            repository.updateAiSettings(conversationId, settings)
            _statusMessage.value = "Nastavení AI uloženo"
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        stopChatSync()
    }
}
