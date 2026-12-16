package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BarberRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val OWNER_ADMIN_EMAIL = "jatindersingh86620@gmail.com"
        private const val COL_SERVICES = "services"
        private const val COL_SHOP_CONFIG = "shop_config"
        private const val DOC_SETTINGS = "settings"
        private const val COL_BOOKED_SLOTS = "booked_slots"
        private const val COL_BOOKINGS = "bookings"
        private const val COL_CUSTOMERS = "customers"
        private const val COL_NOTIFICATIONS = "notifications"
        private const val COL_ADMINS = "admins"
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    fun isBootstrapOwner(user: FirebaseUser?): Boolean {
        if (user == null) return false
        return user.isEmailVerified && user.email == OWNER_ADMIN_EMAIL
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> = flow {
        val user = auth.currentUser
        if (user == null || user.uid != userId || userId.isBlank()) {
            emit(false)
            return@flow
        }
        if (isBootstrapOwner(user)) {
            emit(true)
            return@flow
        }
        val path = "$COL_ADMINS/$userId"
        emitAll(
            db.collection(COL_ADMINS).document(userId)
                .snapshots()
                .map { snapshot -> snapshot.exists() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    emit(false)
                }
        )
    }

    fun observeServices(): Flow<List<ServiceItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COL_SERVICES)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ServiceItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortOrder }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, COL_SERVICES, uid)
                    throw error
                }
        )
    }

    fun observeShopConfig(): Flow<ShopConfig> = flow {
        val uid = requireUserId()
        val path = "$COL_SHOP_CONFIG/$DOC_SETTINGS"
        emitAll(
            db.collection(COL_SHOP_CONFIG).document(DOC_SETTINGS)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ShopConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: ShopConfig()
                    } else {
                        ShopConfig()
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeBookedSlots(): Flow<List<BookedSlot>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COL_BOOKED_SLOTS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookedSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, COL_BOOKED_SLOTS, uid)
                    throw error
                }
        )
    }

    fun observeMyBookings(userId: String): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        emitAll(
            db.collection(COL_BOOKINGS)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Booking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, COL_BOOKINGS, uid)
                    throw error
                }
        )
    }

    fun observeAllBookings(): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COL_BOOKINGS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Booking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, COL_BOOKINGS, uid)
                    throw error
                }
        )
    }

    fun observeMyNotifications(userId: String): Flow<List<CustomerNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        emitAll(
            db.collection(COL_NOTIFICATIONS)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomerNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, COL_NOTIFICATIONS, uid)
                    throw error
                }
        )
    }

    fun observeCustomerProfile(userId: String): Flow<CustomerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "$COL_CUSTOMERS/$userId"
        emitAll(
            db.collection(COL_CUSTOMERS).document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CustomerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun submitBooking(
        customerName: String,
        mobileNumber: String,
        selectedServices: List<ServiceItem>,
        appointmentDate: String,
        appointmentTime: String,
        address: String,
        city: String,
        pincode: String,
        latitude: Double,
        longitude: Double,
        locationShared: Boolean,
        mapsUrl: String,
        distanceKm: Double,
        instructions: String
    ): Result<String> {
        var docPath = COL_BOOKINGS
        return try {
            val uid = requireUserId()
            val userEmail = (auth.currentUser?.email ?: "").take(120)
            val cleanName = customerName.trim()
            val cleanPhone = mobileNumber.trim()
            val cleanAddress = address.trim()
            val cleanCity = city.trim()
            val cleanPin = pincode.trim()
            val cleanInstructions = instructions.trim().take(500)

            require(cleanName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            require(cleanPhone.length in 7..20) { "Please enter a valid mobile number (7-20 characters)." }
            require(selectedServices.isNotEmpty() && selectedServices.size <= 20) { "Please select at least 1 service." }
            require(appointmentDate.length == 10 && !SlotHelper.isPastDate(appointmentDate)) {
                "Please select today or a future appointment date."
            }
            require(appointmentTime.length in 4..20) { "Please select a valid appointment time." }
            require(cleanAddress.length in 5..300) { "Complete home address must be 5-300 characters." }
            require(cleanCity.length in 2..80) { "City must be 2-80 characters." }
            require(cleanPin.length in 3..15) { "Please enter a valid pincode." }

            val slotKey = SlotHelper.makeSlotKey(appointmentDate, appointmentTime)
            val uniqueSuffix = (100000..999999).random().toString()
            val dateCompact = appointmentDate.replace("-", "")
            val bookingCode = "BAH-$uniqueSuffix"
            val bookingDocId = "BAH-${dateCompact}-$uniqueSuffix-${UUID.randomUUID().toString().take(4)}"
            docPath = "$COL_BOOKINGS/$bookingDocId"

            val totalPrice = selectedServices.sumOf { it.price }.coerceIn(0L, 500000L)
            val totalDuration = selectedServices.sumOf { it.durationMinutes }.coerceIn(5L, 600L)

            val slotRef = db.collection(COL_BOOKED_SLOTS).document(slotKey)
            val bookingRef = db.collection(COL_BOOKINGS).document(bookingDocId)

            val slotPayload = mapOf(
                "appointmentDate" to appointmentDate,
                "appointmentTime" to appointmentTime,
                "bookingId" to bookingDocId,
                "userId" to uid,
                "status" to BookingStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val bookingPayload = mapOf(
                "bookingCode" to bookingCode,
                "userId" to uid,
                "userEmail" to userEmail,
                "customerName" to cleanName,
                "mobileNumber" to cleanPhone,
                "serviceIds" to selectedServices.map { it.id },
                "serviceNames" to selectedServices.map { it.name },
                "totalPrice" to totalPrice,
                "totalDurationMinutes" to totalDuration,
                "appointmentDate" to appointmentDate,
                "appointmentTime" to appointmentTime,
                "slotKey" to slotKey,
                "address" to cleanAddress,
                "city" to cleanCity,
                "pincode" to cleanPin,
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "locationShared" to locationShared,
                "mapsUrl" to mapsUrl.take(500),
                "distanceKm" to distanceKm.coerceIn(-1.0, 5000.0),
                "instructions" to cleanInstructions,
                "status" to BookingStatus.PENDING.name,
                "adminNote" to "",
                "notificationSent" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runTransaction { transaction ->
                val existingSlot = transaction.get(slotRef)
                if (existingSlot.exists()) {
                    throw IllegalStateException("This time slot was just booked by another customer. Please pick a different time.")
                }
                transaction.set(slotRef, slotPayload)
                transaction.set(bookingRef, bookingPayload)
            }.await()

            // Save or update customer directory profile non-fatally
            saveCustomerProfileInternal(
                uid = uid,
                name = cleanName,
                email = userEmail,
                mobile = cleanPhone,
                address = cleanAddress,
                city = cleanCity,
                pincode = cleanPin
            )

            Result.success(bookingCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun saveCustomerProfileInternal(
        uid: String,
        name: String,
        email: String,
        mobile: String,
        address: String,
        city: String,
        pincode: String
    ) {
        val custPath = "$COL_CUSTOMERS/$uid"
        try {
            val ref = db.collection(COL_CUSTOMERS).document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "name" to name.take(80),
                        "email" to email.take(120),
                        "mobileNumber" to mobile.take(20),
                        "address" to address.take(300),
                        "city" to city.take(80),
                        "pincode" to pincode.take(15),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name.take(80),
                        "email" to email.take(120),
                        "mobileNumber" to mobile.take(20),
                        "address" to address.take(300),
                        "city" to city.take(80),
                        "pincode" to pincode.take(15),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, custPath)
        }
    }

    suspend fun cancelPendingBookingAsCustomer(booking: Booking): Result<Unit> {
        val docPath = "$COL_BOOKINGS/${booking.id}"
        return try {
            val uid = requireUserId()
            require(booking.id.isNotBlank()) { "Invalid booking ID" }
            require(booking.userId == uid) { "You can only cancel your own booking." }
            require(booking.statusEnum == BookingStatus.PENDING) { "Only pending bookings can be cancelled here." }

            val batch = db.batch()
            val bookingRef = db.collection(COL_BOOKINGS).document(booking.id)
            batch.update(
                bookingRef,
                mapOf(
                    "status" to BookingStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (booking.slotKey.isNotBlank()) {
                batch.delete(db.collection(COL_BOOKED_SLOTS).document(booking.slotKey))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatusAsAdmin(
        booking: Booking,
        newStatus: BookingStatus,
        adminNote: String
    ): Result<Unit> {
        val docPath = "$COL_BOOKINGS/${booking.id}"
        return try {
            requireUserId()
            require(booking.id.isNotBlank()) { "Invalid booking ID" }
            val cleanNote = adminNote.trim().take(300)
            val bookingRef = db.collection(COL_BOOKINGS).document(booking.id)
            val slotRef = if (booking.slotKey.isNotBlank()) {
                db.collection(COL_BOOKED_SLOTS).document(booking.slotKey)
            } else null

            val shouldNotify = newStatus in listOf(
                BookingStatus.ACCEPTED,
                BookingStatus.REJECTED,
                BookingStatus.COMPLETED,
                BookingStatus.CANCELLED
            )

            val notifId = "notif_${booking.id}_${System.currentTimeMillis()}"
            val notifTitle = when (newStatus) {
                BookingStatus.ACCEPTED -> "Booking Accepted!"
                BookingStatus.REJECTED -> "Booking Declined"
                BookingStatus.COMPLETED -> "Appointment Completed"
                BookingStatus.CANCELLED -> "Appointment Cancelled"
                BookingStatus.PENDING -> "Booking Updated"
            }
            val notifMsg = when (newStatus) {
                BookingStatus.ACCEPTED -> "Great news! Your barber confirmed ${booking.bookingCode} for ${booking.appointmentDate} at ${booking.appointmentTime}."
                BookingStatus.REJECTED -> "Sorry, ${booking.bookingCode} (${booking.appointmentDate} ${booking.appointmentTime}) could not be accepted.${if (cleanNote.isNotBlank()) " Reason: $cleanNote" else ""}"
                BookingStatus.COMPLETED -> "Your appointment ${booking.bookingCode} is marked completed. Thank you for grooming with Barber At Home!"
                BookingStatus.CANCELLED -> "Appointment ${booking.bookingCode} was cancelled.${if (cleanNote.isNotBlank()) " Note: $cleanNote" else ""}"
                BookingStatus.PENDING -> "Status updated for ${booking.bookingCode}."
            }.take(400)

            db.runTransaction { transaction ->
                val slotSnap = slotRef?.let { transaction.get(it) }

                transaction.update(
                    bookingRef,
                    mapOf(
                        "status" to newStatus.name,
                        "adminNote" to cleanNote,
                        "notificationSent" to shouldNotify,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (slotRef != null && slotSnap != null && slotSnap.exists()) {
                    when (newStatus) {
                        BookingStatus.ACCEPTED -> {
                            transaction.update(
                                slotRef,
                                mapOf(
                                    "status" to BookingStatus.ACCEPTED.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        BookingStatus.REJECTED,
                        BookingStatus.CANCELLED,
                        BookingStatus.COMPLETED -> {
                            transaction.delete(slotRef)
                        }
                        BookingStatus.PENDING -> Unit
                    }
                }

                if (shouldNotify && booking.userId.isNotBlank()) {
                    val notifRef = db.collection(COL_NOTIFICATIONS).document(notifId)
                    transaction.set(
                        notifRef,
                        mapOf(
                            "userId" to booking.userId,
                            "bookingId" to booking.id,
                            "bookingCode" to booking.bookingCode,
                            "title" to notifTitle,
                            "message" to notifMsg,
                            "status" to newStatus.name,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rescheduleBookingAsAdmin(
        booking: Booking,
        newDate: String,
        newTime: String,
        adminNote: String
    ): Result<Unit> {
        val docPath = "$COL_BOOKINGS/${booking.id}"
        return try {
            requireUserId()
            require(newDate.length == 10 && !SlotHelper.isPastDate(newDate)) {
                "Please choose today or a future date."
            }
            require(newTime.length in 4..20) { "Invalid appointment time." }
            val newSlotKey = SlotHelper.makeSlotKey(newDate, newTime)
            val oldSlotRef = if (booking.slotKey.isNotBlank()) {
                db.collection(COL_BOOKED_SLOTS).document(booking.slotKey)
            } else null
            val newSlotRef = db.collection(COL_BOOKED_SLOTS).document(newSlotKey)
            val bookingRef = db.collection(COL_BOOKINGS).document(booking.id)
            val cleanNote = adminNote.trim().take(300)

            db.runTransaction { transaction ->
                val newSlotSnap = transaction.get(newSlotRef)
                val oldSlotSnap = oldSlotRef?.let { transaction.get(it) }
                if (newSlotKey != booking.slotKey && newSlotSnap.exists()) {
                    throw IllegalStateException("Selected new time slot is already reserved.")
                }

                if (oldSlotRef != null && oldSlotSnap != null && oldSlotSnap.exists() && newSlotKey != booking.slotKey) {
                    transaction.delete(oldSlotRef)
                }

                if (newSlotKey != booking.slotKey || oldSlotSnap == null || !oldSlotSnap.exists()) {
                    val slotStatus = if (booking.statusEnum == BookingStatus.ACCEPTED) {
                        BookingStatus.ACCEPTED.name
                    } else {
                        BookingStatus.PENDING.name
                    }
                    transaction.set(
                        newSlotRef,
                        mapOf(
                            "appointmentDate" to newDate,
                            "appointmentTime" to newTime,
                            "bookingId" to booking.id,
                            "userId" to booking.userId,
                            "status" to slotStatus,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.update(
                    bookingRef,
                    mapOf(
                        "appointmentDate" to newDate,
                        "appointmentTime" to newTime,
                        "slotKey" to newSlotKey,
                        "adminNote" to cleanNote,
                        "notificationSent" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (booking.userId.isNotBlank()) {
                    val notifRef = db.collection(COL_NOTIFICATIONS)
                        .document("notif_${booking.id}_${System.currentTimeMillis()}")
                    transaction.set(
                        notifRef,
                        mapOf(
                            "userId" to booking.userId,
                            "bookingId" to booking.id,
                            "bookingCode" to booking.bookingCode,
                            "title" to "Appointment Rescheduled",
                            "message" to "Your appointment ${booking.bookingCode} was moved to $newDate at $newTime.${if (cleanNote.isNotBlank()) " Note: $cleanNote" else ""}".take(400),
                            "status" to if (booking.statusEnum == BookingStatus.ACCEPTED) BookingStatus.ACCEPTED.name else BookingStatus.ACCEPTED.name,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val docPath = "$COL_NOTIFICATIONS/$notificationId"
        return try {
            requireUserId()
            if (notificationId.isBlank()) return Result.success(Unit)
            db.collection(COL_NOTIFICATIONS).document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultServicesAndConfigIfNeeded(): Result<Unit> {
        return try {
            requireUserId()
            val existingServices = db.collection(COL_SERVICES).limit(1).get().await()
            if (existingServices.isEmpty) {
                val batch = db.batch()
                DefaultCatalog.services.forEach { svc ->
                    val ref = db.collection(COL_SERVICES).document(svc.id)
                    batch.set(
                        ref,
                        mapOf(
                            "name" to svc.name,
                            "description" to svc.description,
                            "price" to svc.price,
                            "durationMinutes" to svc.durationMinutes,
                            "category" to svc.category,
                            "active" to svc.active,
                            "sortOrder" to svc.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            val configRef = db.collection(COL_SHOP_CONFIG).document(DOC_SETTINGS)
            val configSnap = configRef.get().await()
            if (!configSnap.exists()) {
                val defaultConfig = ShopConfig()
                configRef.set(shopConfigToMap(defaultConfig)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COL_SERVICES)
            Result.failure(e)
        }
    }

    suspend fun saveService(service: ServiceItem, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || service.id.isBlank()) {
            "svc_${System.currentTimeMillis()}"
        } else {
            service.id
        }
        val docPath = "$COL_SERVICES/$docId"
        return try {
            requireUserId()
            val cleanName = service.name.trim()
            val cleanDesc = service.description.trim().take(300)
            val cleanCat = service.category.trim().ifBlank { "Grooming" }.take(40)
            require(cleanName.length in 1..80) { "Service name must be 1-80 characters." }
            require(service.price in 0..100000) { "Price must be between 0 and 100000." }
            require(service.durationMinutes in 5..300) { "Duration must be between 5 and 300 minutes." }

            val ref = db.collection(COL_SERVICES).document(docId)
            if (isNew || service.createdAt == null) {
                val existingSnap = ref.get().await()
                if (existingSnap.exists()) {
                    ref.update(
                        mapOf(
                            "name" to cleanName,
                            "description" to cleanDesc,
                            "price" to service.price,
                            "durationMinutes" to service.durationMinutes,
                            "category" to cleanCat,
                            "active" to service.active,
                            "sortOrder" to service.sortOrder.coerceIn(0, 1000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.set(
                        mapOf(
                            "name" to cleanName,
                            "description" to cleanDesc,
                            "price" to service.price,
                            "durationMinutes" to service.durationMinutes,
                            "category" to cleanCat,
                            "active" to service.active,
                            "sortOrder" to service.sortOrder.coerceIn(0, 1000),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "price" to service.price,
                        "durationMinutes" to service.durationMinutes,
                        "category" to cleanCat,
                        "active" to service.active,
                        "sortOrder" to service.sortOrder.coerceIn(0, 1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteService(serviceId: String): Result<Unit> {
        val docPath = "$COL_SERVICES/$serviceId"
        return try {
            requireUserId()
            require(serviceId.isNotBlank()) { "Service ID cannot be blank" }
            db.collection(COL_SERVICES).document(serviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveShopConfig(config: ShopConfig): Result<Unit> {
        val docPath = "$COL_SHOP_CONFIG/$DOC_SETTINGS"
        return try {
            requireUserId()
            require(config.barberName.trim().length in 1..80) { "Barber name must be 1-80 characters." }
            require(config.workStartHour in 0..22) { "Start hour must be 0-22." }
            require(config.workEndHour in (config.workStartHour + 1)..24) { "End hour must be after start hour." }
            require(config.slotDurationMinutes in 15..180) { "Slot duration must be 15-180 minutes." }
            require(config.maxDistanceKm in 1.0..200.0) { "Max service distance must be 1-200 km." }

            db.collection(COL_SHOP_CONFIG).document(DOC_SETTINGS)
                .set(shopConfigToMap(config))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun shopConfigToMap(config: ShopConfig): Map<String, Any> = mapOf(
        "barberName" to config.barberName.trim().ifBlank { "Barber At Home" }.take(80),
        "barberPhone" to config.barberPhone.trim().take(20),
        "workStartHour" to config.workStartHour.coerceIn(0, 22),
        "workEndHour" to config.workEndHour.coerceIn(config.workStartHour + 1, 24),
        "slotDurationMinutes" to config.slotDurationMinutes.coerceIn(15, 180),
        "maxDistanceKm" to config.maxDistanceKm.coerceIn(1.0, 200.0),
        "baseLatitude" to config.baseLatitude.coerceIn(-90.0, 90.0),
        "baseLongitude" to config.baseLongitude.coerceIn(-180.0, 180.0),
        "baseAddress" to config.baseAddress.trim().take(300),
        "holidays" to config.holidays.distinct().take(100),
        "blockedSlots" to config.blockedSlots.distinct().take(200),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
