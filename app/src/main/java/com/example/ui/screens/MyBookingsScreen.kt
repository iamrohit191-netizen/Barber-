package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.CustomerNotification
import com.example.data.SlotHelper
import com.example.ui.UiState
import com.example.ui.components.StatusBadge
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

@Composable
fun MyBookingsScreen(
    bookingsState: UiState<List<Booking>>,
    notifications: List<CustomerNotification>,
    onMarkNotificationRead: (String) -> Unit,
    onCancelPendingBooking: (Booking) -> Unit,
    onBookNowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var bookingToCancel by remember { mutableStateOf<Booking?>(null) }

    if (bookingToCancel != null) {
        AlertDialog(
            onDismissRequest = { bookingToCancel = null },
            containerColor = CharcoalSurface,
            title = { Text("Cancel Booking?", color = ChampagneGold) },
            text = {
                Text(
                    text = "Are you sure you want to cancel ${bookingToCancel!!.bookingCode} for ${bookingToCancel!!.appointmentDate} at ${bookingToCancel!!.appointmentTime}?",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelPendingBooking(bookingToCancel!!)
                        bookingToCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRejected)
                ) {
                    Text("Cancel Booking", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookingToCancel = null }) {
                    Text("Keep", color = WarmGrayText)
                }
            }
        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "My Bookings",
                        style = MaterialTheme.typography.displayMedium,
                        color = ChampagneGold
                    )
                    Text(
                        text = "Live appointment status updates directly from your barber.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGrayText
                    )
                }
            }

            val unreadNotifications = notifications.filter { !it.read }
            if (unreadNotifications.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Updates",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmGold
                    )
                }
                items(unreadNotifications, key = { it.id }) { notif ->
                    val accent = if (notif.status == BookingStatus.ACCEPTED.name) StatusAccepted else StatusRejected
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = GoldContainer),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Notification",
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(onClick = { onMarkNotificationRead(notif.id) }) {
                                Text("Dismiss", color = ChampagneGold)
                            }
                        }
                    }
                }
            }

            when (bookingsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ChampagneGold)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ElevatedCard),
                            border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = bookingsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusRejected,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val bookings = bookingsState.data
                    if (bookings.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EventBusy,
                                        contentDescription = "No bookings yet",
                                        tint = ChampagneGold.copy(alpha = 0.7f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = "No Appointments Yet",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Choose your grooming services and pick a home-visit time slot to get started.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmGrayText
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = onBookNowClick,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ChampagneGold,
                                            contentColor = ObsidianBlack
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("empty_bookings_book_now_button")
                                    ) {
                                        Text("Book Appointment", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(bookings, key = { it.id }) { booking ->
                            CustomerBookingCard(
                                booking = booking,
                                onCancelClick = { bookingToCancel = booking }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerBookingCard(
    booking: Booking,
    onCancelClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                Column {
                    Text(
                        text = "BOOKING ID",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmGrayText
                    )
                    Text(
                        text = booking.bookingCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusBadge(status = booking.statusEnum)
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
                        text = booking.serviceNames.joinToString(" • "),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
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
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = SlotHelper.formatDisplayDate(booking.appointmentDate),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = booking.appointmentTime,
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = WarmGrayText,
                    modifier = Modifier
                        .size(16.dp)
                        .padding(top = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${booking.address}, ${booking.city} - ${booking.pincode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmGrayText
                )
            }

            if (booking.adminNote.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = GoldContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = WarmGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Barber Note: ${booking.adminNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total: ₹${booking.totalPrice}",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                if (booking.statusEnum == BookingStatus.PENDING) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.6f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = null,
                            tint = StatusRejected,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel Request", color = StatusRejected)
                    }
                }
            }
        }
    }
}
