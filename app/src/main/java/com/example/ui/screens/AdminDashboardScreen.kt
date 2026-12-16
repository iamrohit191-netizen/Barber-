package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.BarberRepository
import com.example.data.BookedSlot
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.ServiceItem
import com.example.data.ShopConfig
import com.example.data.SlotHelper
import com.example.ui.UiState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAccepted
import com.example.ui.theme.StatusAcceptedBg
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.StatusRejectedBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGrayText
import com.example.util.LocationAndNotificationHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    currentUserEmail: String,
    allBookingsState: UiState<List<Booking>>,
    servicesState: UiState<List<ServiceItem>>,
    shopConfig: ShopConfig,
    bookedSlots: List<BookedSlot>,
    isBusy: Boolean,
    actionMessage: String?,
    onClearActionMessage: () -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus, String) -> Unit,
    onRescheduleBooking: (Booking, String, String, String) -> Unit,
    onSaveService: (ServiceItem, Boolean) -> Unit,
    onDeleteService: (ServiceItem) -> Unit,
    onSaveShopConfig: (ShopConfig) -> Unit,
    onSwitchAccountSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    if (!isAdmin) {
        var authError by remember { mutableStateOf<String?>(null) }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBlack)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.widthIn(max = 480.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = "Owner Portal",
                        tint = ChampagneGold,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "Owner / Barber Login",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ChampagneGold
                    )
                    Text(
                        text = "Only the verified shop owner Google account (${BarberRepository.OWNER_ADMIN_EMAIL}) can access bookings, accept/reject requests, or edit prices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGrayText,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = ElevatedCard
                    ) {
                        Text(
                            text = "Signed in as: ${currentUserEmail.ifBlank { "Customer Account" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Button(
                        onClick = {
                            signOutUser(credentialManager, scope) {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        authError = null
                                        onSwitchAccountSignIn()
                                    },
                                    onAuthError = { err -> authError = err },
                                    scope = scope
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_switch_account_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGold,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Text("Sign in with Owner Google Account", fontWeight = FontWeight.Bold)
                    }
                    if (authError != null) {
                        Text(
                            text = authError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusRejected
                        )
                    }
                }
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Requests", "All History", "Services", "Schedule")

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }
    var dateFilter by remember { mutableStateOf("") }

    var actionDialogBooking by remember { mutableStateOf<Pair<Booking, BookingStatus>?>(null) }
    var actionNoteInput by remember { mutableStateOf("") }
    var rescheduleTarget by remember { mutableStateOf<Booking?>(null) }
    var whatsAppFeedback by remember { mutableStateOf<String?>(null) }

    if (actionDialogBooking != null) {
        val (targetBooking, targetStatus) = actionDialogBooking!!
        AlertDialog(
            onDismissRequest = { actionDialogBooking = null },
            containerColor = CharcoalSurface,
            title = {
                Text(
                    text = if (targetStatus == BookingStatus.REJECTED) "Reject Booking" else "Cancel Booking",
                    color = StatusRejected
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${targetBooking.bookingCode} • ${targetBooking.customerName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = actionNoteInput,
                        onValueChange = { actionNoteInput = it },
                        label = { Text("Reason / Note for Customer (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBookingStatus(targetBooking, targetStatus, actionNoteInput)
                        actionDialogBooking = null
                        actionNoteInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRejected)
                ) {
                    Text("Confirm ${targetStatus.name}", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    actionDialogBooking = null
                    actionNoteInput = ""
                }) {
                    Text("Back", color = WarmGrayText)
                }
            }
        )
    }

    if (rescheduleTarget != null) {
        RescheduleBookingDialog(
            booking = rescheduleTarget!!,
            shopConfig = shopConfig,
            bookedSlots = bookedSlots,
            onDismiss = { rescheduleTarget = null },
            onConfirm = { newDate, newTime, note ->
                onRescheduleBooking(rescheduleTarget!!, newDate, newTime, note)
                rescheduleTarget = null
            }
        )
    }

    val allBookings = (allBookingsState as? UiState.Success)?.data ?: emptyList()
    val pendingCount = allBookings.count { it.statusEnum == BookingStatus.PENDING }
    val acceptedCount = allBookings.count { it.statusEnum == BookingStatus.ACCEPTED }
    val rejectedCount = allBookings.count { it.statusEnum == BookingStatus.REJECTED }
    val completedCount = allBookings.count { it.statusEnum == BookingStatus.COMPLETED }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = CharcoalSurface,
            contentColor = ChampagneGold,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                val label = if (index == 0 && pendingCount > 0) "$title ($pendingCount)" else title
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = label,
                            color = if (selectedTab == index) ChampagneGold else WarmGrayText,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        if (actionMessage != null || whatsAppFeedback != null) {
            Surface(
                color = GoldContainer,
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = whatsAppFeedback ?: actionMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        onClearActionMessage()
                        whatsAppFeedback = null
                    }) {
                        Text("OK", color = ChampagneGold)
                    }
                }
            }
        }

        when (selectedTab) {
            0, 1 -> {
                val showOnlyPending = selectedTab == 0
                val filteredBookings = remember(allBookings, showOnlyPending, searchQuery, statusFilter, dateFilter) {
                    allBookings.filter { b ->
                        val matchesTab = if (showOnlyPending) {
                            b.statusEnum == BookingStatus.PENDING || b.statusEnum == BookingStatus.ACCEPTED
                        } else true
                        val matchesStatus = statusFilter == null || b.statusEnum == statusFilter
                        val q = searchQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            b.customerName.lowercase().contains(q) ||
                            b.mobileNumber.lowercase().contains(q) ||
                            b.bookingCode.lowercase().contains(q)
                        val matchesDate = dateFilter.isBlank() || b.appointmentDate == dateFilter.trim()
                        matchesTab && matchesStatus && matchesQuery && matchesDate
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Dashboard Stats
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 3
                        ) {
                            StatTile("Total", allBookings.size, ChampagneGold, Modifier.weight(1f))
                            StatTile("Pending", pendingCount, StatusPending, Modifier.weight(1f))
                            StatTile("Accepted", acceptedCount, StatusAccepted, Modifier.weight(1f))
                            StatTile("Rejected", rejectedCount, StatusRejected, Modifier.weight(1f))
                            StatTile("Completed", completedCount, StatusCompleted, Modifier.weight(1f))
                        }
                    }

                    if (!showOnlyPending) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Search, contentDescription = null, tint = ChampagneGold)
                                    },
                                    label = { Text("Search by customer name, phone, or Booking ID") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_search_bookings_input")
                                )
                                OutlinedTextField(
                                    value = dateFilter,
                                    onValueChange = { dateFilter = it },
                                    label = { Text("Filter by Date (YYYY-MM-DD, optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = statusFilter == null,
                                        onClick = { statusFilter = null },
                                        label = { Text("All") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GoldContainer,
                                            selectedLabelColor = WarmGold
                                        )
                                    )
                                    BookingStatus.entries.forEach { st ->
                                        FilterChip(
                                            selected = statusFilter == st,
                                            onClick = { statusFilter = if (statusFilter == st) null else st },
                                            label = { Text(st.name) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = GoldContainer,
                                                selectedLabelColor = WarmGold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (allBookingsState) {
                        is UiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = ChampagneGold)
                                }
                            }
                        }
                        is UiState.Error -> {
                            item {
                                Text(
                                    text = allBookingsState.message,
                                    color = StatusRejected,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (filteredBookings.isEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (showOnlyPending) {
                                                "No pending or active bookings right now."
                                            } else {
                                                "No bookings match your search filters."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = WarmGrayText,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }
                            } else {
                                items(filteredBookings, key = { it.id }) { booking ->
                                    AdminBookingCard(
                                        booking = booking,
                                        maxDistanceKm = shopConfig.maxDistanceKm,
                                        isBusy = isBusy,
                                        onAccept = {
                                            onUpdateBookingStatus(booking, BookingStatus.ACCEPTED, "")
                                        },
                                        onReject = {
                                            actionNoteInput = ""
                                            actionDialogBooking = booking to BookingStatus.REJECTED
                                        },
                                        onComplete = {
                                            onUpdateBookingStatus(booking, BookingStatus.COMPLETED, booking.adminNote)
                                        },
                                        onCancel = {
                                            actionNoteInput = ""
                                            actionDialogBooking = booking to BookingStatus.CANCELLED
                                        },
                                        onReschedule = { rescheduleTarget = booking },
                                        onOpenMaps = {
                                            val fallback = "${booking.address}, ${booking.city} ${booking.pincode}"
                                            val url = booking.mapsUrl.ifBlank {
                                                LocationAndNotificationHelper.buildMapsUrl(
                                                    booking.latitude,
                                                    booking.longitude,
                                                    booking.address,
                                                    booking.city,
                                                    booking.pincode
                                                )
                                            }
                                            LocationAndNotificationHelper.openGoogleMaps(context, url, fallback)
                                        },
                                        onSendWhatsApp = {
                                            val result = LocationAndNotificationHelper.launchWhatsAppNotification(
                                                context = context,
                                                phoneNumber = booking.mobileNumber,
                                                booking = booking,
                                                status = booking.statusEnum
                                            )
                                            if (result == LocationAndNotificationHelper.WhatsAppLaunchResult.WHATSAPP_NOT_INSTALLED) {
                                                whatsAppFeedback = "WhatsApp is not installed on this device. Trying SMS composer instead."
                                                LocationAndNotificationHelper.launchSmsFallback(
                                                    context = context,
                                                    phoneNumber = booking.mobileNumber,
                                                    message = "Barber At Home (${booking.bookingCode}): Your appointment on ${booking.appointmentDate} at ${booking.appointmentTime} is ${booking.status}."
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                AdminServicesPanel(
                    servicesState = servicesState,
                    isBusy = isBusy,
                    onSaveService = onSaveService,
                    onDeleteService = onDeleteService
                )
            }
            3 -> {
                AdminSchedulePanel(
                    shopConfig = shopConfig,
                    bookedSlots = bookedSlots,
                    isBusy = isBusy,
                    onSaveShopConfig = onSaveShopConfig
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = CharcoalSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmGrayText
            )
        }
    }
}

@Composable
private fun AdminBookingCard(
    booking: Booking,
    maxDistanceKm: Double,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onReschedule: () -> Unit,
    onOpenMaps: () -> Unit,
    onSendWhatsApp: () -> Unit
) {
    val overDistance = booking.distanceKm > maxDistanceKm

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(
            width = if (booking.statusEnum == BookingStatus.PENDING) 1.5.dp else 1.dp,
            color = if (booking.statusEnum == BookingStatus.PENDING) ChampagneGold.copy(alpha = 0.7f) else SubtleBorder
        )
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
                Column {
                    Text(
                        text = booking.customerName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "ID: ${booking.bookingCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
                StatusBadge(status = booking.statusEnum)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Phone,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = booking.mobileNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Total: ₹${booking.totalPrice} (${booking.totalDurationMinutes}m)",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmGold,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = ElevatedCard
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = booking.serviceNames.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${SlotHelper.formatDisplayDate(booking.appointmentDate)} • ${booking.appointmentTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmGold
                            )
                        }
                    }
                }
            }

            // Address & Distance
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier
                        .size(16.dp)
                        .padding(top = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${booking.address}, ${booking.city} - ${booking.pincode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (booking.distanceKm >= 0.0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            if (overDistance) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Beyond max service distance",
                                    tint = StatusRejected,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (overDistance) {
                                    "${booking.distanceKm} km away (Exceeds ${maxDistanceKm.toInt()} km limit)"
                                } else {
                                    "${booking.distanceKm} km away (Within ${maxDistanceKm.toInt()} km limit)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overDistance) StatusRejected else StatusAccepted
                            )
                        }
                    }
                }
            }

            if (booking.instructions.isNotBlank()) {
                Text(
                    text = "Notes: ${booking.instructions}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmGrayText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenMaps,
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_open_maps_${booking.bookingCode}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open Maps", color = ChampagneGold)
                }

                OutlinedButton(
                    onClick = onSendWhatsApp,
                    border = BorderStroke(1.dp, StatusAccepted.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_whatsapp_${booking.bookingCode}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sms,
                        contentDescription = null,
                        tint = StatusAccepted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", color = StatusAccepted)
                }
            }

            // Green ACCEPT & Red REJECT buttons for PENDING
            if (booking.statusEnum == BookingStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAccept,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusAccepted,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("accept_booking_button_${booking.bookingCode}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("ACCEPT BOOKING", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onReject,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusRejected,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("reject_booking_button_${booking.bookingCode}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("REJECT BOOKING", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (booking.statusEnum == BookingStatus.ACCEPTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onComplete,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGold,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("complete_booking_${booking.bookingCode}")
                    ) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Complete", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onReschedule,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.6f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.EditCalendar, contentDescription = "Reschedule", tint = WarmGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reschedule", color = WarmGold)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.6f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel", color = StatusRejected)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RescheduleBookingDialog(
    booking: Booking,
    shopConfig: ShopConfig,
    bookedSlots: List<BookedSlot>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var selectedDate by remember { mutableStateOf(booking.appointmentDate) }
    var selectedTime by remember { mutableStateOf(booking.appointmentTime) }
    var note by remember { mutableStateOf(booking.adminNote) }

    val dates = remember { SlotHelper.upcomingDates(14) }
    val bookedKeys = remember(bookedSlots) { bookedSlots.map { it.id }.toSet() }
    val slots = remember(selectedDate, shopConfig, bookedKeys) {
        SlotHelper.generateSlotsForDate(selectedDate, shopConfig, bookedKeys)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        title = { Text("Reschedule ${booking.bookingCode}", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dates.forEach { d ->
                        FilterChip(
                            selected = selectedDate == d,
                            onClick = {
                                selectedDate = d
                                selectedTime = ""
                            },
                            label = { Text(SlotHelper.formatDisplayDate(d)) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    slots.filter { it.isAvailable }.take(12).forEach { slot ->
                        val active = selectedTime == slot.timeLabel
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ChampagneGold else ElevatedCard,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTime = slot.timeLabel }
                        ) {
                            Text(
                                text = slot.timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ObsidianBlack else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reschedule Note") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedDate, selectedTime, note) },
                enabled = selectedTime.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) {
                Text("Save New Slot", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = WarmGrayText)
            }
        }
    )
}
