package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookedSlot
import com.example.data.ServiceItem
import com.example.data.ShopConfig
import com.example.data.SlotHelper
import com.example.ui.BookingFormState
import com.example.ui.UiState
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAccepted
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGrayText
import com.example.util.LocationAndNotificationHelper
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BookAppointmentScreen(
    formState: BookingFormState,
    servicesState: UiState<List<ServiceItem>>,
    shopConfig: ShopConfig,
    bookedSlots: List<BookedSlot>,
    onToggleService: (String) -> Unit,
    onUpdateForm: ((BookingFormState) -> BookingFormState) -> Unit,
    onSetLocating: (Boolean) -> Unit,
    onApplyLocation: (Double, Double, String) -> Unit,
    onLocationError: (String) -> Unit,
    onSubmitBooking: (List<ServiceItem>, ShopConfig) -> Unit,
    onDismissSuccessAndTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }

    val allServices = (servicesState as? UiState.Success)?.data?.filter { it.active } ?: emptyList()
    val selectedServices = allServices.filter { formState.selectedServiceIds.contains(it.id) }
    val totalPrice = selectedServices.sumOf { it.price }
    val totalDuration = selectedServices.sumOf { it.durationMinutes }

    val bookedKeys = remember(bookedSlots) { bookedSlots.map { it.id }.toSet() }
    val slotsForSelectedDate = remember(formState.appointmentDate, shopConfig, bookedKeys) {
        SlotHelper.generateSlotsForDate(
            isoDate = formState.appointmentDate,
            config = shopConfig,
            bookedSlotKeys = bookedKeys
        )
    }

    val upcomingDays = remember { SlotHelper.upcomingDates(10) }

    val fetchGpsLocation: () -> Unit = {
        onSetLocating(true)
        scope.launch {
            val result = LocationAndNotificationHelper.fetchCurrentLocation(context)
            result.fold(
                onSuccess = { captured ->
                    onApplyLocation(captured.latitude, captured.longitude, captured.mapsUrl)
                },
                onFailure = { err ->
                    onLocationError(err.localizedMessage ?: "Failed to read current GPS location.")
                }
            )
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (granted) {
            fetchGpsLocation()
        } else {
            onLocationError("Location permission denied. You can still type or paste a Google Maps link manually.")
        }
    }

    if (formState.submittedBookingCode != null) {
        AlertDialog(
            onDismissRequest = onDismissSuccessAndTrack,
            containerColor = CharcoalSurface,
            icon = {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Booking Submitted",
                    tint = StatusAccepted,
                    modifier = Modifier.size(44.dp)
                )
            },
            title = {
                Text(
                    text = "Request Submitted",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChampagneGold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = GoldContainer,
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "BOOKING ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGold
                            )
                            Text(
                                text = formState.submittedBookingCode,
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.booking_submitted_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissSuccessAndTrack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier.testTag("track_submitted_booking_button")
                ) {
                    Text("View My Bookings", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showDatePicker) {
        val todayMidnightUtc = remember {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis >= todayMidnightUtc
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            val iso = SlotHelper.formatIsoDate(
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            )
                            onUpdateForm { it.copy(appointmentDate = iso, appointmentTime = "") }
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select", color = ChampagneGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = WarmGrayText)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Book Home Visit",
                        style = MaterialTheme.typography.displayMedium,
                        color = ChampagneGold
                    )
                    Text(
                        text = "Select services, time slot & doorstep address. The barber will confirm your slot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGrayText
                    )
                }
            }

            // 1. Multi-service selection
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "1. Select Services",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampagneGold
                            )
                            if (selectedServices.isNotEmpty()) {
                                Text(
                                    text = "₹$totalPrice • $totalDuration min",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WarmGold
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allServices.forEach { svc ->
                                val isSelected = formState.selectedServiceIds.contains(svc.id)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onToggleService(svc.id) },
                                    label = {
                                        Text("${svc.name} • ₹${svc.price}")
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldContainer,
                                        selectedLabelColor = WarmGold
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = SubtleBorder,
                                        selectedBorderColor = ChampagneGold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 2. Date & Time Slot Selection
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "2. Appointment Date & Time",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampagneGold
                            )
                            TextButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.testTag("open_date_picker_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = "Pick date from calendar",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Calendar", color = ChampagneGold)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            upcomingDays.forEach { iso ->
                                val isHoliday = shopConfig.holidays.contains(iso)
                                val selected = formState.appointmentDate == iso
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateForm {
                                            it.copy(appointmentDate = iso, appointmentTime = "")
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (isHoliday) "${SlotHelper.formatDisplayDate(iso)} (Closed)"
                                            else SlotHelper.formatDisplayDate(iso)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldContainer,
                                        selectedLabelColor = WarmGold
                                    )
                                )
                            }
                        }

                        if (shopConfig.holidays.contains(formState.appointmentDate)) {
                            Text(
                                text = "Barber is unavailable on this date (Holiday). Please pick another date.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusRejected
                            )
                        } else if (slotsForSelectedDate.isEmpty()) {
                            Text(
                                text = "No available slots for this date.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmGrayText
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = WarmGrayText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Available Time Slots",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmGrayText
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                slotsForSelectedDate.forEach { slot ->
                                    val selected = formState.appointmentTime == slot.timeLabel
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            !slot.isAvailable -> ElevatedCard.copy(alpha = 0.45f)
                                            selected -> ChampagneGold
                                            else -> ElevatedCard
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                !slot.isAvailable -> SubtleBorder.copy(alpha = 0.5f)
                                                selected -> ChampagneGold
                                                else -> SubtleBorder
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = slot.isAvailable) {
                                                onUpdateForm { it.copy(appointmentTime = slot.timeLabel) }
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = slot.timeLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = when {
                                                    !slot.isAvailable -> WarmGrayText.copy(alpha = 0.5f)
                                                    selected -> ObsidianBlack
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (slot.reason != null) {
                                                Text(
                                                    text = slot.reason,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StatusRejected.copy(alpha = 0.75f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Contact & Home Address + GPS Location
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "3. Your Details & Home Location",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampagneGold
                        )

                        OutlinedTextField(
                            value = formState.fullName,
                            onValueChange = { v -> onUpdateForm { it.copy(fullName = v) } },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("booking_full_name_input")
                        )

                        OutlinedTextField(
                            value = formState.mobileNumber,
                            onValueChange = { v -> onUpdateForm { it.copy(mobileNumber = v) } },
                            label = { Text("Mobile Number (WhatsApp / Call) *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("booking_mobile_input")
                        )

                        OutlinedTextField(
                            value = formState.address,
                            onValueChange = { v -> onUpdateForm { it.copy(address = v) } },
                            label = { Text("Complete Home Address (House/Flat, Street, Landmark) *") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("booking_address_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = formState.city,
                                onValueChange = { v -> onUpdateForm { it.copy(city = v) } },
                                label = { Text("City *") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("booking_city_input")
                            )
                            OutlinedTextField(
                                value = formState.pincode,
                                onValueChange = { v -> onUpdateForm { it.copy(pincode = v) } },
                                label = { Text("Pincode *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("booking_pincode_input")
                            )
                        }

                        // Google Maps Location Sharing
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = ElevatedCard,
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Google Maps Home Location",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (LocationAndNotificationHelper.hasLocationPermission(context)) {
                                                fetchGpsLocation()
                                            } else {
                                                locationPermissionLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                                        Manifest.permission.ACCESS_FINE_LOCATION
                                                    )
                                                )
                                            }
                                        },
                                        enabled = !formState.isLocating,
                                        border = BorderStroke(1.dp, ChampagneGold),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("share_current_location_button")
                                    ) {
                                        if (formState.isLocating) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = ChampagneGold,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.MyLocation,
                                                contentDescription = null,
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Share Current Location", color = ChampagneGold)
                                        }
                                    }

                                    if (formState.mapsUrl.isNotBlank() || formState.address.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                val url = formState.mapsUrl.ifBlank {
                                                    LocationAndNotificationHelper.buildMapsUrl(
                                                        formState.latitude,
                                                        formState.longitude,
                                                        formState.address,
                                                        formState.city,
                                                        formState.pincode
                                                    )
                                                }
                                                LocationAndNotificationHelper.openGoogleMaps(
                                                    context,
                                                    url,
                                                    "${formState.address}, ${formState.city} ${formState.pincode}"
                                                )
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.OpenInNew,
                                                contentDescription = "Preview in Google Maps",
                                                tint = WarmGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                if (formState.locationShared) {
                                    val distText = if (shopConfig.baseLatitude != 0.0 || shopConfig.baseLongitude != 0.0) {
                                        val km = SlotHelper.calculateDistanceKm(
                                            shopConfig.baseLatitude,
                                            shopConfig.baseLongitude,
                                            formState.latitude,
                                            formState.longitude
                                        )
                                        " • Est. $km km from barber (max ${shopConfig.maxDistanceKm.toInt()} km)"
                                    } else ""
                                    Text(
                                        text = "GPS Pin Attached (${String.format("%.4f", formState.latitude)}, ${String.format("%.4f", formState.longitude)})$distText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusAccepted
                                    )
                                }

                                OutlinedTextField(
                                    value = formState.mapsUrl,
                                    onValueChange = { v -> onUpdateForm { it.copy(mapsUrl = v) } },
                                    label = { Text("Google Maps Link (auto-filled or paste link)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("booking_maps_url_input")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = formState.instructions,
                            onValueChange = { v -> onUpdateForm { it.copy(instructions = v) } },
                            label = { Text("Additional Instructions (gate code, style notes)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("booking_instructions_input")
                        )
                    }
                }
            }

            if (formState.errorMessage != null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = StatusRejected.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusRejected,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { onSubmitBooking(allServices, shopConfig) },
                    enabled = !formState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("submit_booking_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBlack
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (formState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ObsidianBlack,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (totalPrice > 0) "SUBMIT BOOKING • ₹$totalPrice" else "SUBMIT BOOKING",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
