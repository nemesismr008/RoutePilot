package com.routepilot.app.ui.screens.addressbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.preferences.UserSettings
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.domain.geocoding.PhotonNominatimGeocoder
import com.routepilot.app.util.FormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ContactSortOrder(val label: String) {
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    DATE_DESC("Newest first"),
    VISIT_DESC("Most visited")
}

@HiltViewModel
class AddressBookViewModel @Inject constructor(
    private val repository: RoutePilotRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val geocoder: PhotonNominatimGeocoder
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val allRoutes: StateFlow<List<RouteEntity>> = repository.observeActiveRoutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchByName = MutableStateFlow(true)
    val searchByName: StateFlow<Boolean> = _searchByName.asStateFlow()

    private val _searchByAddress = MutableStateFlow(true)
    val searchByAddress: StateFlow<Boolean> = _searchByAddress.asStateFlow()

    private val _searchByPhone = MutableStateFlow(true)
    val searchByPhone: StateFlow<Boolean> = _searchByPhone.asStateFlow()

    private val _favoritesOnly = MutableStateFlow(false)
    val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    private val _selectedColorHex = MutableStateFlow<String?>(null)
    val selectedColorHex: StateFlow<String?> = _selectedColorHex.asStateFlow()

    private val _sortOrder = MutableStateFlow(ContactSortOrder.NAME_ASC)
    val sortOrder: StateFlow<ContactSortOrder> = _sortOrder.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    private val _isMapView = MutableStateFlow(false)
    val isMapView: StateFlow<Boolean> = _isMapView.asStateFlow()

    private val _editingContact = MutableStateFlow<ContactEntity?>(null)
    val editingContact: StateFlow<ContactEntity?> = _editingContact.asStateFlow()

    private val _showCreateEditDialog = MutableStateFlow(false)
    val showCreateEditDialog: StateFlow<Boolean> = _showCreateEditDialog.asStateFlow()

    private val _showAddToRouteDialog = MutableStateFlow(false)
    val showAddToRouteDialog: StateFlow<Boolean> = _showAddToRouteDialog.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    val filteredContacts: StateFlow<List<ContactEntity>> = combine(
        repository.observeAllContacts(),
        _searchQuery,
        _searchByName,
        _searchByAddress,
        _searchByPhone,
        _favoritesOnly,
        _selectedGroup,
        _selectedColorHex,
        _sortOrder
    ) { params ->
        @Suppress("UNCHECKED_CAST")
        val contacts = params[0] as List<ContactEntity>
        val query = (params[1] as String).trim().lowercase()
        val byName = params[2] as Boolean
        val byAddress = params[3] as Boolean
        val byPhone = params[4] as Boolean
        val favOnly = params[5] as Boolean
        val group = params[6] as String?
        val color = params[7] as String?
        val sort = params[8] as ContactSortOrder

        contacts.filter { contact ->
            if (favOnly && !contact.isFavorite) return@filter false
            if (group != null && contact.groupName != group) return@filter false
            if (color != null && contact.colorHex != color) return@filter false

            if (query.isBlank()) return@filter true

            val matchesName = byName && contact.name.lowercase().contains(query)
            val matchesAddress = byAddress && (
                contact.address.lowercase().contains(query) ||
                contact.street.lowercase().contains(query) ||
                contact.city.lowercase().contains(query)
            )
            val matchesPhone = byPhone && contact.phone.contains(query)

            matchesName || matchesAddress || matchesPhone
        }.let { list ->
            when (sort) {
                ContactSortOrder.NAME_ASC -> list.sortedBy { it.name.lowercase() }
                ContactSortOrder.NAME_DESC -> list.sortedByDescending { it.name.lowercase() }
                ContactSortOrder.DATE_DESC -> list.sortedByDescending { it.createdAtMillis }
                ContactSortOrder.VISIT_DESC -> list.sortedByDescending { it.visitCount }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleSearchByName() {
        _searchByName.value = !_searchByName.value
    }

    fun toggleSearchByAddress() {
        _searchByAddress.value = !_searchByAddress.value
    }

    fun toggleSearchByPhone() {
        _searchByPhone.value = !_searchByPhone.value
    }

    fun toggleFavoritesOnly() {
        _favoritesOnly.value = !_favoritesOnly.value
    }

    fun setSelectedGroup(group: String?) {
        _selectedGroup.value = group
    }

    fun setSelectedColorHex(color: String?) {
        _selectedColorHex.value = color
    }

    fun setSortOrder(order: ContactSortOrder) {
        _sortOrder.value = order
    }

    fun toggleMapView() {
        _isMapView.value = !_isMapView.value
    }

    fun toggleContactSelection(id: Long) {
        val current = _selectedIds.value.toMutableSet()
        if (current.contains(id)) current.remove(id) else current.add(id)
        _selectedIds.value = current
    }

    fun selectAll() {
        _selectedIds.value = filteredContacts.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun toggleFavorite(contactId: Long, isFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleContactFavorite(contactId, !isFavorite)
        }
    }

    fun deleteContact(contact: ContactEntity) {
        viewModelScope.launch {
            repository.deleteContact(contact)
            val current = _selectedIds.value.toMutableSet()
            current.remove(contact.id)
            _selectedIds.value = current
            _userMessage.value = "Contact '${contact.name}' deleted"
        }
    }

    fun deleteSelectedContacts() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteContactsByIds(ids)
            _selectedIds.value = emptySet()
            _userMessage.value = "Deleted ${ids.size} contact(s)"
        }
    }

    fun openCreateContactDialog() {
        _editingContact.value = null
        _showCreateEditDialog.value = true
    }

    fun openEditContactDialog(contact: ContactEntity) {
        _editingContact.value = contact
        _showCreateEditDialog.value = true
    }

    fun dismissCreateEditDialog() {
        _showCreateEditDialog.value = false
        _editingContact.value = null
    }

    fun saveContact(contact: ContactEntity) {
        viewModelScope.launch {
            repository.saveContactsBatch(listOf(contact))
            _showCreateEditDialog.value = false
            _editingContact.value = null
            _userMessage.value = "Contact '${contact.name}' saved"
        }
    }

    fun openAddToRouteDialog() {
        if (_selectedIds.value.isEmpty()) {
            _userMessage.value = "Please select at least one contact"
            return
        }
        _showAddToRouteDialog.value = true
    }

    fun dismissAddToRouteDialog() {
        _showAddToRouteDialog.value = false
    }

    fun addSelectedToExistingRoute(routeId: Long) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.addContactsToRoute(routeId, ids)
            _selectedIds.value = emptySet()
            _showAddToRouteDialog.value = false
            _userMessage.value = "Added ${ids.size} stops to route"
        }
    }

    fun createNewRouteFromSelected(routeName: String) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val s = preferencesRepository.settingsFlow.first()
            val now = System.currentTimeMillis()
            val finalName = routeName.ifBlank {
                "Route - ${FormatUtils.formatDateTime(now, s.dateFormatPattern, s.timeFormatPattern)}"
            }
            val newRouteId = repository.createOrUpdateRoute(
                RouteEntity(
                    name = finalName,
                    dateMillis = now,
                    countryRegion = s.countryRegion,
                    countryCode = s.countryCode
                )
            )
            repository.addContactsToRoute(newRouteId, ids)
            _selectedIds.value = emptySet()
            _showAddToRouteDialog.value = false
            _userMessage.value = "Created route with ${ids.size} stops"
        }
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }
}
