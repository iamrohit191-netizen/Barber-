package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class BookingStatus(val label: String) {
    PENDING("Pending Confirmation"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): BookingStatus =
            entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class ServiceItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Long = 0L,
    val durationMinutes: Long = 30L,
    val category: String = "Hair",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopConfig(
    @DocumentId val id: String = "settings",
    val barberName: String = "Barber At Home",
    val barberPhone: String = "",
    val workStartHour: Long = 9L,
    val workEndHour: Long = 21L,
    val slotDurationMinutes: Long = 30L,
    val maxDistanceKm: Double = 15.0,
    val baseLatitude: Double = 0.0,
    val baseLongitude: Double = 0.0,
    val baseAddress: String = "",
    val holidays: List<String> = emptyList(),
    val blockedSlots: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookedSlot(
    @DocumentId val id: String = "",
    val appointmentDate: String = "",
    val appointmentTime: String = "",
    val bookingId: String = "",
    val userId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val bookingCode: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val customerName: String = "",
    val mobileNumber: String = "",
    val serviceIds: List<String> = emptyList(),
    val serviceNames: List<String> = emptyList(),
    val totalPrice: Long = 0L,
    val totalDurationMinutes: Long = 30L,
    val appointmentDate: String = "",
    val appointmentTime: String = "",
    val slotKey: String = "",
    val address: String = "",
    val city: String = "",
    val pincode: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationShared: Boolean = false,
    val mapsUrl: String = "",
    val distanceKm: Double = -1.0,
    val instructions: String = "",
    val status: String = BookingStatus.PENDING.name,
    val adminNote: String = "",
    val notificationSent: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: BookingStatus
        get() = BookingStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingId: String = "",
    val bookingCode: String = "",
    val title: String = "",
    val message: String = "",
    val status: String = BookingStatus.ACCEPTED.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val address: String = "",
    val city: String = "",
    val pincode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DefaultCatalog {
    val services = listOf(
        ServiceItem(
            id = "svc_haircut",
            name = "Haircut",
            description = "Precision scissor & clipper cut tailored to your face shape, styled to finish.",
            price = 299L,
            durationMinutes = 30L,
            category = "Hair",
            active = true,
            sortOrder = 1L
        ),
        ServiceItem(
            id = "svc_beard_trimming",
            name = "Beard Trimming",
            description = "Sharp razor line-up, fade shaping, and nourishing beard oil finish.",
            price = 199L,
            durationMinutes = 20L,
            category = "Beard",
            active = true,
            sortOrder = 2L
        ),
        ServiceItem(
            id = "svc_haircut_beard_combo",
            name = "Haircut + Beard Combo",
            description = "Complete executive grooming package with signature haircut and sculpted beard.",
            price = 449L,
            durationMinutes = 45L,
            category = "Combo",
            active = true,
            sortOrder = 3L
        ),
        ServiceItem(
            id = "svc_facial",
            name = "Facial",
            description = "Deep-cleansing charcoal & gold glow facial with steam and blackhead removal.",
            price = 699L,
            durationMinutes = 45L,
            category = "Skin",
            active = true,
            sortOrder = 4L
        ),
        ServiceItem(
            id = "svc_hair_wash",
            name = "Hair Wash",
            description = "Refreshing scalp cleanse and conditioning rinse at your convenience.",
            price = 149L,
            durationMinutes = 15L,
            category = "Hair",
            active = true,
            sortOrder = 5L
        ),
        ServiceItem(
            id = "svc_hair_styling",
            name = "Hair Styling",
            description = "Event-ready blow-dry, matte clay, or pomade sculpting for any occasion.",
            price = 249L,
            durationMinutes = 20L,
            category = "Hair",
            active = true,
            sortOrder = 6L
        ),
        ServiceItem(
            id = "svc_hair_colour",
            name = "Hair Colour",
            description = "Ammonia-free natural black, espresso, or fashion tint with even coverage.",
            price = 599L,
            durationMinutes = 45L,
            category = "Color",
            active = true,
            sortOrder = 7L
        ),
        ServiceItem(
            id = "svc_head_massage",
            name = "Head Massage",
            description = "Relaxing warm herbal oil champi massage to relieve stress and tension.",
            price = 249L,
            durationMinutes = 25L,
            category = "Spa",
            active = true,
            sortOrder = 8L
        )
    )
}

object SlotHelper {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
    }
    private val displayDateFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US)

    fun todayIso(): String = dateFormat.format(Date())

    fun formatIsoDate(year: Int, monthZeroBased: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return dateFormat.format(cal.time)
    }

    fun upcomingDates(days: Int = 14): List<String> {
        val cal = Calendar.getInstance()
        return (0 until days).map { offset ->
            val copy = cal.clone() as Calendar
            copy.add(Calendar.DAY_OF_YEAR, offset)
            dateFormat.format(copy.time)
        }
    }

    fun formatDisplayDate(isoDate: String): String {
        return try {
            val parsed = dateFormat.parse(isoDate) ?: return isoDate
            displayDateFormat.format(parsed)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun isPastDate(isoDate: String): Boolean {
        return try {
            val selected = dateFormat.parse(isoDate) ?: return true
            val today = dateFormat.parse(todayIso()) ?: return false
            selected.before(today)
        } catch (_: Exception) {
            true
        }
    }

    fun makeSlotKey(isoDate: String, timeLabel: String): String {
        val sanitizedTime = timeLabel
            .uppercase(Locale.US)
            .replace(":", "")
            .replace(" ", "_")
            .replace(Regex("[^A-Z0-9_\\-]"), "")
        return "${isoDate}_$sanitizedTime"
    }

    fun makeBlockEntry(isoDate: String, timeLabel: String): String = "$isoDate|$timeLabel"

    data class TimeSlotOption(
        val timeLabel: String,
        val slotKey: String,
        val isAvailable: Boolean,
        val reason: String? = null
    )

    fun generateSlotsForDate(
        isoDate: String,
        config: ShopConfig,
        bookedSlotKeys: Set<String>
    ): List<TimeSlotOption> {
        if (isPastDate(isoDate)) return emptyList()
        if (config.holidays.contains(isoDate)) return emptyList()

        val startMinutes = (config.workStartHour.toInt().coerceIn(0, 22)) * 60
        val endMinutes = (config.workEndHour.toInt().coerceIn(1, 24)) * 60
        val step = config.slotDurationMinutes.toInt().coerceIn(15, 180)
        if (endMinutes <= startMinutes) return emptyList()

        val nowCal = Calendar.getInstance()
        val isToday = isoDate == todayIso()
        val currentMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE) + 15

        val results = mutableListOf<TimeSlotOption>()
        var m = startMinutes
        while (m < endMinutes) {
            val hour24 = m / 60
            val minute = m % 60
            val label = formatMinutesTo12Hour(hour24, minute)
            val key = makeSlotKey(isoDate, label)
            val blockEntry = makeBlockEntry(isoDate, label)
            val isPastTime = isToday && m <= currentMinutes
            val isBlocked = config.blockedSlots.contains(blockEntry)
            val isBooked = bookedSlotKeys.contains(key)

            val reason = when {
                isPastTime -> "Past"
                isBlocked -> "Blocked"
                isBooked -> "Booked"
                else -> null
            }
            results += TimeSlotOption(
                timeLabel = label,
                slotKey = key,
                isAvailable = reason == null,
                reason = reason
            )
            m += step
        }
        return results
    }

    fun formatMinutesTo12Hour(hour24: Int, minute: Int): String {
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
    }

    fun calculateDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        if (lat1 == 0.0 && lon1 == 0.0) return -1.0
        if (lat2 == 0.0 && lon2 == 0.0) return -1.0
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return Math.round(r * c * 10.0) / 10.0
    }
}
