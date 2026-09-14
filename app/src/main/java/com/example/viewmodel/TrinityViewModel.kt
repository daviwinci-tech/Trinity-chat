package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.TrinityRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class TrinityViewModel : ViewModel() {
    private val repository = TrinityRepository()

    val currentUser = repository.currentUser
    val conversations = repository.conversations
    val messagesMap = repository.messagesMap
    val aiSettingsMap = repository.aiSettingsMap

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun login(email: String, pass: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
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

    fun register(email: String, pass: String, displayName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.register(email, pass, displayName)
            _isLoading.value = false
            if (result.isSuccess) {
                onResult(true)
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Registrace selhala"
                onResult(false)
            }
        }
    }

    fun logout() {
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

    fun sendMessage(conversationId: String, content: String, replyTo: String? = null) {
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(conversationId, content, replyTo)
        }
    }

    fun createConversation(title: String, type: String, memberIds: List<String>, hasAi: Boolean, onDone: (String) -> Unit) {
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

    fun executeAiAction(actionType: String, messageContent: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.executeAiAction(actionType, messageContent)
            result.onSuccess { onResult(it) }
                .onFailure { onResult("Chyba při volání AI: ${it.message}") }
        }
    }

    fun updateAiSettings(conversationId: String, settings: AiSettings) {
        repository.updateAiSettings(conversationId, settings)
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
