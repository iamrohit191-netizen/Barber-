package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.BarberRepository
import com.example.ui.BarberViewModel
import com.example.ui.UiState
import com.example.ui.components.AuthScreen
import com.example.ui.components.BarberBrandLogo
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BookAppointmentScreen
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.MyBookingsScreen
import com.example.ui.theme.BarberAtHomeTheme
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.WarmGrayText
import com.example.util.LocationAndNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class AppDestination(val label: String) {
    HOME("Home"),
    BOOK("Book"),
    MY_BOOKINGS("My Bookings"),
    OWNER("Owner")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BarberAtHomeTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            BarberAtHomeAppShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty(),
                onSignOut = {
                    signOutUser(credentialManager, scope)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarberAtHomeAppShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: BarberViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BarberViewModel(
                    repository = BarberRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val isAdmin by viewModel.isAdminState.collectAsStateWithLifecycle()
    val servicesState by viewModel.servicesState.collectAsStateWithLifecycle()
    val shopConfig by viewModel.shopConfigState.collectAsStateWithLifecycle()
    val bookedSlots by viewModel.bookedSlotsState.collectAsStateWithLifecycle()
    val myBookingsState by viewModel.myBookingsState.collectAsStateWithLifecycle()
    val allBookingsState by viewModel.allBookingsState.collectAsStateWithLifecycle()
    val notifications by viewModel.notificationsState.collectAsStateWithLifecycle()
    val formState by viewModel.bookingForm.collectAsStateWithLifecycle()
    val adminActionMessage by viewModel.adminActionMessage.collectAsStateWithLifecycle()
    val isAdminBusy by viewModel.isAdminBusy.collectAsStateWithLifecycle()

    var currentDest by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    val shownNotificationIds = remember { mutableSetOf<String>() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Dispatch genuine Android system notifications for new unread Firestore notifications
    LaunchedEffect(notifications) {
        notifications.filter { !it.read }.forEach { notif ->
            if (shownNotificationIds.add(notif.id)) {
                LocationAndNotificationHelper.showBookingStatusNotification(
                    context = context,
                    notificationIdInt = notif.id.hashCode(),
                    title = notif.title,
                    body = notif.message
                )
            }
        }
    }

    if (currentDest != AppDestination.HOME) {
        BackHandler {
            currentDest = AppDestination.HOME
        }
    }

    val unreadCount = notifications.count { !it.read }
    val pendingAdminCount = (allBookingsState as? UiState.Success)?.data?.count {
        it.status == "PENDING"
    } ?: 0

    // Adaptive layout check using BoxWithConstraints at shell level
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (currentDest != AppDestination.HOME) {
                    TopAppBar(
                        title = { BarberBrandLogo(compact = true) },
                        actions = {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Logout,
                                    contentDescription = "Sign out",
                                    tint = WarmGrayText
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = CharcoalSurface
                        )
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = CharcoalSurface,
                        contentColor = ChampagneGold
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    DestinationIcon(
                                        dest = dest,
                                        unreadNotifications = unreadCount,
                                        pendingAdmin = if (isAdmin) pendingAdminCount else 0
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = WarmGrayText,
                                    unselectedTextColor = WarmGrayText
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CharcoalSurface,
                        contentColor = ChampagneGold
                    ) {
                        AppDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = {
                                    DestinationIcon(
                                        dest = dest,
                                        unreadNotifications = unreadCount,
                                        pendingAdmin = if (isAdmin) pendingAdminCount else 0
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(
                                imageVector = Icons.Filled.Logout,
                                contentDescription = "Sign out",
                                tint = WarmGrayText
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentDest) {
                        AppDestination.HOME -> CustomerHomeScreen(
                            servicesState = servicesState,
                            selectedServiceIds = formState.selectedServiceIds,
                            shopConfig = shopConfig,
                            userDisplayName = userDisplayName,
                            onToggleService = viewModel::toggleServiceSelection,
                            onNavigateToBooking = { currentDest = AppDestination.BOOK },
                            onNavigateToMyBookings = { currentDest = AppDestination.MY_BOOKINGS }
                        )
                        AppDestination.BOOK -> BookAppointmentScreen(
                            formState = formState,
                            servicesState = servicesState,
                            shopConfig = shopConfig,
                            bookedSlots = bookedSlots,
                            onToggleService = viewModel::toggleServiceSelection,
                            onUpdateForm = viewModel::updateFormField,
                            onSetLocating = viewModel::setLocating,
                            onApplyLocation = viewModel::applyCapturedLocation,
                            onLocationError = viewModel::setLocationError,
                            onSubmitBooking = viewModel::submitBooking,
                            onDismissSuccessAndTrack = {
                                viewModel.dismissBookingSuccess()
                                currentDest = AppDestination.MY_BOOKINGS
                            }
                        )
                        AppDestination.MY_BOOKINGS -> MyBookingsScreen(
                            bookingsState = myBookingsState,
                            notifications = notifications,
                            onMarkNotificationRead = viewModel::markNotificationRead,
                            onCancelPendingBooking = viewModel::cancelMyPendingBooking,
                            onBookNowClick = { currentDest = AppDestination.BOOK }
                        )
                        AppDestination.OWNER -> AdminDashboardScreen(
                            isAdmin = isAdmin,
                            currentUserEmail = userEmail,
                            allBookingsState = allBookingsState,
                            servicesState = servicesState,
                            shopConfig = shopConfig,
                            bookedSlots = bookedSlots,
                            isBusy = isAdminBusy,
                            actionMessage = adminActionMessage,
                            onClearActionMessage = viewModel::clearAdminMessage,
                            onUpdateBookingStatus = viewModel::updateBookingStatus,
                            onRescheduleBooking = viewModel::rescheduleBooking,
                            onSaveService = viewModel::saveService,
                            onDeleteService = viewModel::deleteService,
                            onSaveShopConfig = viewModel::saveShopConfig,
                            onSwitchAccountSignIn = { currentDest = AppDestination.OWNER }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: AppDestination,
    unreadNotifications: Int,
    pendingAdmin: Int
) {
    val icon = when (dest) {
        AppDestination.HOME -> Icons.Filled.ContentCut
        AppDestination.BOOK -> Icons.Filled.CalendarMonth
        AppDestination.MY_BOOKINGS -> Icons.Filled.EventNote
        AppDestination.OWNER -> Icons.Filled.AdminPanelSettings
    }
    val badgeCount = when (dest) {
        AppDestination.MY_BOOKINGS -> unreadNotifications
        AppDestination.OWNER -> pendingAdmin
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = dest.label, modifier = Modifier.size(22.dp))
        }
    } else {
        Icon(imageVector = icon, contentDescription = dest.label, modifier = Modifier.size(22.dp))
    }
}
