package com.routepilot.app.ui.screens.messaging

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.local.entity.MessageTemplateEntity
import com.routepilot.app.data.repository.RoutePilotRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MessageTemplatesViewModel @Inject constructor(
    private val repository: RoutePilotRepository
) : ViewModel() {

    val templates: StateFlow<List<MessageTemplateEntity>> = repository.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _editingTemplate = MutableStateFlow<MessageTemplateEntity?>(null)
    val editingTemplate: StateFlow<MessageTemplateEntity?> = _editingTemplate.asStateFlow()

    private val _showEditDialog = MutableStateFlow(false)
    val showEditDialog: StateFlow<Boolean> = _showEditDialog.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    init {
        seedDefaultTemplatesIfEmpty()
    }

    private fun seedDefaultTemplatesIfEmpty() {
        viewModelScope.launch {
            val existing = repository.getTemplatesSnapshot()
            if (existing.isEmpty()) {
                val defaults = listOf(
                    MessageTemplateEntity(
                        title = "On My Way",
                        body = "Hello {name}, I am on my way with your delivery to {address}. Estimated arrival is {eta}.",
                        channel = "ALL",
                        isDefault = true
                    ),
                    MessageTemplateEntity(
                        title = "Arrived at Location",
                        body = "Hello {name}, I have arrived at {address}. Please come out or let me know where to leave your parcel.",
                        channel = "ALL",
                        isDefault = false
                    ),
                    MessageTemplateEntity(
                        title = "Delivery Completed",
                        body = "Hello {name}, your package has been successfully delivered. Thank you!",
                        channel = "ALL",
                        isDefault = false
                    ),
                    MessageTemplateEntity(
                        title = "Missed Delivery Attempt",
                        body = "Hello {name}, I attempted delivery at {address} but could not reach you. Notes: {notes}. Please reply or call to reschedule.",
                        channel = "ALL",
                        isDefault = false
                    )
                )
                defaults.forEach { repository.saveMessageTemplate(it) }
            }
        }
    }

    fun openCreateDialog() {
        _editingTemplate.value = null
        _showEditDialog.value = true
    }

    fun openEditDialog(template: MessageTemplateEntity) {
        _editingTemplate.value = template
        _showEditDialog.value = true
    }

    fun dismissDialog() {
        _showEditDialog.value = false
        _editingTemplate.value = null
    }

    fun saveTemplate(template: MessageTemplateEntity) {
        viewModelScope.launch {
            repository.saveMessageTemplate(template)
            _showEditDialog.value = false
            _editingTemplate.value = null
            _userMessage.value = "Template '${template.title}' saved"
        }
    }

    fun deleteTemplate(template: MessageTemplateEntity) {
        viewModelScope.launch {
            repository.deleteMessageTemplate(template)
            _userMessage.value = "Template '${template.title}' deleted"
        }
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }
}
