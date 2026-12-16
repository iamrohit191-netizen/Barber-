package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BarberRepository
import com.example.data.BookedSlot
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.CustomerNotification
import com.example.data.CustomerProfile
import com.example.data.DefaultCatalog
import com.example.data.ServiceItem
import com.example.data.ShopConfig
import com.example.data.SlotHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BookingFormState(
    val fullName: String = "",
    val mobileNumber: String = "",
    val selectedServiceIds: Set<String> = emptySet(),
    val appointmentDate: String = SlotHelper.todayIso(),
    val appointmentTime: String = "",
    val address: String = "",
    val city: String = "",
    val pincode: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationShared: Boolean = false,
    val mapsUrl: String = "",
    val instructions: String = "",
    val isSubmitting: Boolean = false,
    val isLocating: Boolean = false,
    val errorMessage: String? = null,
    val submittedBookingCode: String? = null
)

class BarberViewModel(
    private val repository: BarberRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    private companion object {
        const val TAG = "BarberViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    val isAdminState: StateFlow<Boolean> = repository.observeIsAdmin(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false
        )

    val servicesState: StateFlow<UiState<List<ServiceItem>>> = repository.observeServices()
        .map { list ->
            val resolved = list.ifEmpty { DefaultCatalog.services }
            UiState.Success(resolved) as UiState<List<ServiceItem>>
        }
        .unwrapFirestoreErrors("Failed to load services")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val shopConfigState: StateFlow<ShopConfig> = repository.observeShopConfig()
        .catch { error ->
            unwrapOrRethrow(error, "shop_config")
            emit(ShopConfig())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ShopConfig()
        )

    val bookedSlotsState: StateFlow<List<BookedSlot>> = repository.observeBookedSlots()
        .catch { error ->
            unwrapOrRethrow(error, "booked_slots")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val myBookingsState: StateFlow<UiState<List<Booking>>> = repository.observeMyBookings(currentUserId)
        .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
        .unwrapFirestoreErrors("Failed to load your bookings")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<List<CustomerNotification>> = repository.observeMyNotifications(currentUserId)
        .catch { error ->
            unwrapOrRethrow(error, "notifications")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val allBookingsState: StateFlow<UiState<List<Booking>>> = isAdminState
        .flatMapLatest { isAdmin ->
            if (!isAdmin) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeAllBookings()
                    .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
                    .unwrapFirestoreErrors("Failed to load admin bookings")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val customerProfileState: StateFlow<CustomerProfile?> = repository.observeCustomerProfile(currentUserId)
        .catch { error ->
            unwrapOrRethrow(error, "customer_profile")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    private val _bookingForm = MutableStateFlow(
        BookingFormState(fullName = userDisplayName)
    )
    val bookingForm: StateFlow<BookingFormState> = _bookingForm.asStateFlow()

    private val _adminActionMessage = MutableStateFlow<String?>(null)
    val adminActionMessage: StateFlow<String?> = _adminActionMessage.asStateFlow()

    private val _isAdminBusy = MutableStateFlow(false)
    val isAdminBusy: StateFlow<Boolean> = _isAdminBusy.asStateFlow()

    private var seededOnAdminSession = false

    init {
        viewModelScope.launch {
            isAdminState.collect { isAdmin ->
                if (isAdmin && !seededOnAdminSession) {
                    seededOnAdminSession = true
                    repository.seedDefaultServicesAndConfigIfNeeded()
                }
            }
        }
        viewModelScope.launch {
            customerProfileState.collect { profile ->
                if (profile != null) {
                    val cur = _bookingForm.value
                    _bookingForm.value = cur.copy(
                        fullName = cur.fullName.ifBlank { profile.name.ifBlank { userDisplayName } },
                        mobileNumber = cur.mobileNumber.ifBlank { profile.mobileNumber },
                        address = cur.address.ifBlank { profile.address },
                        city = cur.city.ifBlank { profile.city },
                        pincode = cur.pincode.ifBlank { profile.pincode }
                    )
                }
            }
        }
    }

    fun toggleServiceSelection(serviceId: String) {
        val current = _bookingForm.value.selectedServiceIds
        val updated = if (current.contains(serviceId)) {
            current - serviceId
        } else {
            current + serviceId
        }
        _bookingForm.value = _bookingForm.value.copy(
            selectedServiceIds = updated,
            errorMessage = null
        )
    }

    fun selectSingleServiceAndStartBooking(serviceId: String) {
        val current = _bookingForm.value.selectedServiceIds
        val updated = if (current.isEmpty()) setOf(serviceId) else current + serviceId
        _bookingForm.value = _bookingForm.value.copy(
            selectedServiceIds = updated,
            errorMessage = null
        )
    }

    fun updateFormField(transform: (BookingFormState) -> BookingFormState) {
        _bookingForm.value = transform(_bookingForm.value).copy(errorMessage = null)
    }

    fun setLocating(locating: Boolean) {
        _bookingForm.value = _bookingForm.value.copy(isLocating = locating, errorMessage = null)
    }

    fun applyCapturedLocation(latitude: Double, longitude: Double, mapsUrl: String) {
        _bookingForm.value = _bookingForm.value.copy(
            latitude = latitude,
            longitude = longitude,
            locationShared = true,
            mapsUrl = mapsUrl,
            isLocating = false,
            errorMessage = null
        )
    }

    fun setLocationError(message: String) {
        _bookingForm.value = _bookingForm.value.copy(
            isLocating = false,
            errorMessage = message
        )
    }

    fun dismissBookingSuccess() {
        _bookingForm.value = _bookingForm.value.copy(
            submittedBookingCode = null,
            selectedServiceIds = emptySet(),
            appointmentTime = "",
            instructions = ""
        )
    }

    fun clearFormError() {
        _bookingForm.value = _bookingForm.value.copy(errorMessage = null)
    }

    fun submitBooking(allServices: List<ServiceItem>, shopConfig: ShopConfig) {
        val form = _bookingForm.value
        val selected = allServices.filter { form.selectedServiceIds.contains(it.id) && it.active }

        val cleanPhoneDigits = form.mobileNumber.filter { it.isDigit() }
        val validationError = when {
            form.fullName.trim().length < 2 -> "Please enter your full name."
            cleanPhoneDigits.length < 10 -> "Please enter a valid 10-digit mobile number."
            selected.isEmpty() -> "Please select at least one barber service."
            SlotHelper.isPastDate(form.appointmentDate) -> "Cannot book an appointment in the past."
            shopConfig.holidays.contains(form.appointmentDate) -> "The selected date is marked as a holiday. Please choose another day."
            form.appointmentTime.isBlank() -> "Please select an available time slot."
            form.address.trim().length < 5 -> "Please enter your complete home address."
            form.city.trim().length < 2 -> "Please enter your city."
            form.pincode.trim().length < 4 -> "Please enter a valid pincode."
            else -> null
        }

        if (validationError != null) {
            _bookingForm.value = form.copy(errorMessage = validationError)
            return
        }

        val resolvedMapsUrl = form.mapsUrl.trim().ifBlank {
            if (form.latitude != 0.0 || form.longitude != 0.0) {
                "https://maps.google.com/?q=${form.latitude},${form.longitude}"
            } else {
                ""
            }
        }

        val distKm = if (form.locationShared || (form.latitude != 0.0 || form.longitude != 0.0)) {
            SlotHelper.calculateDistanceKm(
                shopConfig.baseLatitude,
                shopConfig.baseLongitude,
                form.latitude,
                form.longitude
            )
        } else {
            -1.0
        }

        viewModelScope.launch {
            _bookingForm.value = form.copy(isSubmitting = true, errorMessage = null)
            val result = repository.submitBooking(
                customerName = form.fullName,
                mobileNumber = form.mobileNumber,
                selectedServices = selected,
                appointmentDate = form.appointmentDate,
                appointmentTime = form.appointmentTime,
                address = form.address,
                city = form.city,
                pincode = form.pincode,
                latitude = form.latitude,
                longitude = form.longitude,
                locationShared = form.locationShared || resolvedMapsUrl.isNotBlank(),
                mapsUrl = resolvedMapsUrl,
                distanceKm = distKm,
                instructions = form.instructions
            )
            result.fold(
                onSuccess = { code ->
                    _bookingForm.value = _bookingForm.value.copy(
                        isSubmitting = false,
                        submittedBookingCode = code,
                        errorMessage = null
                    )
                },
                onFailure = { error ->
                    _bookingForm.value = _bookingForm.value.copy(
                        isSubmitting = false,
                        errorMessage = error.localizedMessage ?: "Failed to submit booking. Please try again."
                    )
                }
            )
        }
    }

    fun cancelMyPendingBooking(booking: Booking) {
        viewModelScope.launch {
            val result = repository.cancelPendingBookingAsCustomer(booking)
            result.onFailure { err ->
                _adminActionMessage.value = err.localizedMessage ?: "Could not cancel booking."
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun updateBookingStatus(
        booking: Booking,
        status: BookingStatus,
        adminNote: String = ""
    ) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val result = repository.updateBookingStatusAsAdmin(booking, status, adminNote)
            _isAdminBusy.value = false
            result.fold(
                onSuccess = {
                    _adminActionMessage.value = when (status) {
                        BookingStatus.ACCEPTED -> "Booking ${booking.bookingCode} ACCEPTED. Customer notified in-app."
                        BookingStatus.REJECTED -> "Booking ${booking.bookingCode} REJECTED & slot released. Customer notified in-app."
                        BookingStatus.COMPLETED -> "Booking ${booking.bookingCode} marked COMPLETED."
                        BookingStatus.CANCELLED -> "Booking ${booking.bookingCode} CANCELLED & slot released."
                        BookingStatus.PENDING -> "Booking updated."
                    }
                },
                onFailure = { err ->
                    _adminActionMessage.value = err.localizedMessage ?: "Failed to update booking."
                }
            )
        }
    }

    fun rescheduleBooking(
        booking: Booking,
        newDate: String,
        newTime: String,
        adminNote: String
    ) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val result = repository.rescheduleBookingAsAdmin(booking, newDate, newTime, adminNote)
            _isAdminBusy.value = false
            result.fold(
                onSuccess = {
                    _adminActionMessage.value = "Booking ${booking.bookingCode} rescheduled to $newDate at $newTime."
                },
                onFailure = { err ->
                    _adminActionMessage.value = err.localizedMessage ?: "Failed to reschedule booking."
                }
            )
        }
    }

    fun saveService(service: ServiceItem, isNew: Boolean) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val result = repository.saveService(service, isNew)
            _isAdminBusy.value = false
            result.fold(
                onSuccess = {
                    _adminActionMessage.value = "${service.name} saved."
                },
                onFailure = { err ->
                    _adminActionMessage.value = err.localizedMessage ?: "Failed to save service."
                }
            )
        }
    }

    fun deleteService(service: ServiceItem) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val result = repository.deleteService(service.id)
            _isAdminBusy.value = false
            result.fold(
                onSuccess = {
                    _adminActionMessage.value = "${service.name} removed."
                },
                onFailure = { err ->
                    _adminActionMessage.value = err.localizedMessage ?: "Failed to remove service."
                }
            )
        }
    }

    fun saveShopConfig(config: ShopConfig) {
        viewModelScope.launch {
            _isAdminBusy.value = true
            val result = repository.saveShopConfig(config)
            _isAdminBusy.value = false
            result.fold(
                onSuccess = {
                    _adminActionMessage.value = "Availability & service settings saved."
                },
                onFailure = { err ->
                    _adminActionMessage.value = err.localizedMessage ?: "Failed to save settings."
                }
            )
        }
    }

    fun clearAdminMessage() {
        _adminActionMessage.value = null
    }

    private fun <T> Flow<UiState<T>>.unwrapFirestoreErrors(fallbackMsg: String): Flow<UiState<T>> =
        catch { error ->
            val root = unwrapOrRethrow(error, fallbackMsg)
            emit(UiState.Error(root.localizedMessage ?: fallbackMsg))
        }

    private fun unwrapOrRethrow(error: Throwable, contextTag: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $contextTag", rootError)
        return rootError
    }
}
