package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BookedSlot
import com.example.data.ServiceItem
import com.example.data.ShopConfig
import com.example.data.SlotHelper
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

@Composable
fun AdminServicesPanel(
    servicesState: UiState<List<ServiceItem>>,
    isBusy: Boolean,
    onSaveService: (ServiceItem, Boolean) -> Unit,
    onDeleteService: (ServiceItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val services = (servicesState as? UiState.Success)?.data ?: emptyList()
    var editingService by remember { mutableStateOf<Pair<ServiceItem, Boolean>?>(null) }

    if (editingService != null) {
        val (target, isNew) = editingService!!
        EditServiceDialog(
            initial = target,
            isNew = isNew,
            onDismiss = { editingService = null },
            onSave = { updated ->
                onSaveService(updated, isNew)
                editingService = null
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Manage Services & Prices",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ChampagneGold
                    )
                    Text(
                        text = "Add, edit prices, or hide services.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGrayText
                    )
                }
                Button(
                    onClick = {
                        editingService = ServiceItem(
                            sortOrder = (services.size + 1).toLong()
                        ) to true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_add_service_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontWeight = FontWeight.Bold)
                }
            }
        }

        items(services, key = { it.id }) { svc ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = svc.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "₹${svc.price} • ${svc.durationMinutes} min • ${svc.category}${if (!svc.active) " (Hidden)" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGold
                        )
                    }
                    IconButton(
                        onClick = { editingService = svc to false },
                        enabled = !isBusy
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit ${svc.name}",
                            tint = ChampagneGold
                        )
                    }
                    IconButton(
                        onClick = { onDeleteService(svc) },
                        enabled = !isBusy
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete ${svc.name}",
                            tint = StatusRejected
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditServiceDialog(
    initial: ServiceItem,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ServiceItem) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var priceText by remember { mutableStateOf(if (initial.price > 0) initial.price.toString() else "") }
    var durationText by remember { mutableStateOf(initial.durationMinutes.toString()) }
    var category by remember { mutableStateOf(initial.category) }
    var active by remember { mutableStateOf(initial.active) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        title = { Text(if (isNew) "Add Service" else "Edit Service", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Service Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Price (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Minutes *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Hair, Beard, Spa...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible to Customers", color = MaterialTheme.colorScheme.onSurface)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toLongOrNull() ?: 0L
                    val mins = (durationText.toLongOrNull() ?: 30L).coerceIn(5L, 300L)
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            description = description.trim(),
                            price = price,
                            durationMinutes = mins,
                            category = category.trim().ifBlank { "Grooming" },
                            active = active
                        )
                    )
                },
                enabled = name.isNotBlank() && priceText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = WarmGrayText)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSchedulePanel(
    shopConfig: ShopConfig,
    bookedSlots: List<BookedSlot>,
    isBusy: Boolean,
    onSaveShopConfig: (ShopConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var barberName by remember(shopConfig) { mutableStateOf(shopConfig.barberName) }
    var barberPhone by remember(shopConfig) { mutableStateOf(shopConfig.barberPhone) }
    var startHour by remember(shopConfig) { mutableStateOf(shopConfig.workStartHour.toString()) }
    var endHour by remember(shopConfig) { mutableStateOf(shopConfig.workEndHour.toString()) }
    var slotMinutes by remember(shopConfig) { mutableStateOf(shopConfig.slotDurationMinutes.toString()) }
    var maxDistKm by remember(shopConfig) { mutableStateOf(shopConfig.maxDistanceKm.toString()) }
    var baseLat by remember(shopConfig) { mutableStateOf(shopConfig.baseLatitude) }
    var baseLng by remember(shopConfig) { mutableStateOf(shopConfig.baseLongitude) }
    var baseAddress by remember(shopConfig) { mutableStateOf(shopConfig.baseAddress) }
    var holidays by remember(shopConfig) { mutableStateOf(shopConfig.holidays) }
    var blockedSlots by remember(shopConfig) { mutableStateOf(shopConfig.blockedSlots) }

    var selectedManageDate by remember { mutableStateOf(SlotHelper.todayIso()) }
    var locationStatus by remember { mutableStateOf<String?>(null) }

    val dates = remember { SlotHelper.upcomingDates(14) }
    val bookedKeys = remember(bookedSlots) { bookedSlots.map { it.id }.toSet() }

    val captureBaseLocation: () -> Unit = {
        scope.launch {
            val result = LocationAndNotificationHelper.fetchCurrentLocation(context)
            result.fold(
                onSuccess = { loc ->
                    baseLat = loc.latitude
                    baseLng = loc.longitude
                    locationStatus = "Shop base location updated (${String.format("%.4f", baseLat)}, ${String.format("%.4f", baseLng)})"
                },
                onFailure = { err ->
                    locationStatus = err.localizedMessage ?: "Failed to read GPS coordinates."
                }
            )
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        ) {
            captureBaseLocation()
        } else {
            locationStatus = "Location permission denied."
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        text = "Working Hours & Service Area",
                        style = MaterialTheme.typography.titleLarge,
                        color = ChampagneGold
                    )
                    OutlinedTextField(
                        value = barberName,
                        onValueChange = { barberName = it },
                        label = { Text("Business / Barber Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = barberPhone,
                        onValueChange = { barberPhone = it },
                        label = { Text("Barber Contact Phone") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startHour,
                            onValueChange = { startHour = it.filter { c -> c.isDigit() } },
                            label = { Text("Start Hour (0-22)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endHour,
                            onValueChange = { endHour = it.filter { c -> c.isDigit() } },
                            label = { Text("End Hour (1-24)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = slotMinutes,
                            onValueChange = { slotMinutes = it.filter { c -> c.isDigit() } },
                            label = { Text("Slot Duration (min)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxDistKm,
                            onValueChange = { maxDistKm = it },
                            label = { Text("Max Distance (km)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = baseAddress,
                        onValueChange = { baseAddress = it },
                        label = { Text("Barber Base Neighborhood / Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            if (LocationAndNotificationHelper.hasLocationPermission(context)) {
                                captureBaseLocation()
                            } else {
                                permLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        },
                        border = BorderStroke(1.dp, ChampagneGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Set Current GPS as Shop Base", color = ChampagneGold)
                    }
                    if (locationStatus != null || (baseLat != 0.0 || baseLng != 0.0)) {
                        Text(
                            text = locationStatus ?: "Base Coordinates: ${String.format("%.4f", baseLat)}, ${String.format("%.4f", baseLng)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAccepted
                        )
                    }
                }
            }
        }

        // Holidays & Blocked Time Slots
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
                        text = "Holidays & Blocked Slots",
                        style = MaterialTheme.typography.titleLarge,
                        color = ChampagneGold
                    )
                    Text(
                        text = "Select a date to toggle a full-day holiday or block individual time slots.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGrayText
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dates.forEach { d ->
                            val isHol = holidays.contains(d)
                            FilterChip(
                                selected = selectedManageDate == d,
                                onClick = { selectedManageDate = d },
                                label = {
                                    Text(if (isHol) "${SlotHelper.formatDisplayDate(d)} (Holiday)" else SlotHelper.formatDisplayDate(d))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = WarmGold
                                )
                            )
                        }
                    }

                    val isSelectedHoliday = holidays.contains(selectedManageDate)
                    OutlinedButton(
                        onClick = {
                            holidays = if (isSelectedHoliday) {
                                holidays - selectedManageDate
                            } else {
                                holidays + selectedManageDate
                            }
                        },
                        border = BorderStroke(1.dp, if (isSelectedHoliday) StatusAccepted else StatusRejected),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = if (isSelectedHoliday) StatusAccepted else StatusRejected, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSelectedHoliday) "Re-open $selectedManageDate" else "Mark $selectedManageDate as Holiday",
                            color = if (isSelectedHoliday) StatusAccepted else StatusRejected
                        )
                    }

                    if (!isSelectedHoliday) {
                        val previewConfig = shopConfig.copy(
                            workStartHour = (startHour.toLongOrNull() ?: 9L).coerceIn(0L, 22L),
                            workEndHour = (endHour.toLongOrNull() ?: 21L).coerceIn(1L, 24L),
                            slotDurationMinutes = (slotMinutes.toLongOrNull() ?: 30L).coerceIn(15L, 180L),
                            holidays = holidays,
                            blockedSlots = blockedSlots
                        )
                        val slots = SlotHelper.generateSlotsForDate(selectedManageDate, previewConfig, bookedKeys)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            slots.forEach { slot ->
                                val entry = SlotHelper.makeBlockEntry(selectedManageDate, slot.timeLabel)
                                val isBlocked = blockedSlots.contains(entry)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isBlocked) StatusRejected.copy(alpha = 0.25f) else ElevatedCard,
                                    border = BorderStroke(1.dp, if (isBlocked) StatusRejected else SubtleBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            blockedSlots = if (isBlocked) blockedSlots - entry else blockedSlots + entry
                                        }
                                ) {
                                    Text(
                                        text = if (isBlocked) "${slot.timeLabel} (Blocked)" else slot.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isBlocked) StatusRejected else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    val sH = (startHour.toLongOrNull() ?: 9L).coerceIn(0L, 22L)
                    val eH = (endHour.toLongOrNull() ?: 21L).coerceIn(sH + 1L, 24L)
                    val dur = (slotMinutes.toLongOrNull() ?: 30L).coerceIn(15L, 180L)
                    val dist = (maxDistKm.toDoubleOrNull() ?: 15.0).coerceIn(1.0, 200.0)
                    onSaveShopConfig(
                        ShopConfig(
                            barberName = barberName.trim().ifBlank { "Barber At Home" },
                            barberPhone = barberPhone.trim(),
                            workStartHour = sH,
                            workEndHour = eH,
                            slotDurationMinutes = dur,
                            maxDistanceKm = dist,
                            baseLatitude = baseLat,
                            baseLongitude = baseLng,
                            baseAddress = baseAddress.trim(),
                            holidays = holidays,
                            blockedSlots = blockedSlots
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("admin_save_schedule_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("SAVE AVAILABILITY SETTINGS", fontWeight = FontWeight.Bold)
            }
        }
    }
}
