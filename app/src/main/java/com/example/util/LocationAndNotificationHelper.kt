package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Booking
import com.example.data.BookingStatus
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import java.net.URLEncoder

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val mapsUrl: String
)

object LocationAndNotificationHelper {

    private const val CHANNEL_ID = "barber_booking_updates"
    private const val CHANNEL_NAME = "Booking Status Updates"

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    suspend fun fetchCurrentLocation(context: Context): Result<CapturedLocation> {
        if (!hasLocationPermission(context)) {
            return Result.failure(SecurityException("Location permission not granted"))
        }
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val tokenSource = CancellationTokenSource()
            @Suppress("MissingPermission")
            val location = client.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                tokenSource.token
            ).await() ?: @Suppress("MissingPermission") client.lastLocation.await()

            if (location != null) {
                val lat = location.latitude
                val lng = location.longitude
                val url = "https://maps.google.com/?q=$lat,$lng"
                Result.success(CapturedLocation(lat, lng, url))
            } else {
                Result.failure(IllegalStateException("Unable to read GPS coordinates. Please make sure device location is turned on or enter your Google Maps link manually."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildMapsUrl(
        latitude: Double,
        longitude: Double,
        address: String,
        city: String,
        pincode: String
    ): String {
        return if (latitude != 0.0 || longitude != 0.0) {
            "https://maps.google.com/?q=$latitude,$longitude"
        } else {
            val query = listOf(address, city, pincode).filter { it.isNotBlank() }.joinToString(", ")
            val encoded = URLEncoder.encode(query, "UTF-8")
            "https://maps.google.com/?q=$encoded"
        }
    }

    fun openGoogleMaps(context: Context, mapsUrl: String, addressFallback: String): Boolean {
        val targetUri = if (mapsUrl.startsWith("http://") || mapsUrl.startsWith("https://")) {
            Uri.parse(mapsUrl)
        } else {
            val encoded = URLEncoder.encode(addressFallback, "UTF-8")
            Uri.parse("https://maps.google.com/?q=$encoded")
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    enum class WhatsAppLaunchResult {
        LAUNCHED_WHATSAPP,
        WHATSAPP_NOT_INSTALLED
    }

    fun launchWhatsAppNotification(
        context: Context,
        phoneNumber: String,
        booking: Booking,
        status: BookingStatus
    ): WhatsAppLaunchResult {
        val cleanDigits = phoneNumber.filter { it.isDigit() }
        val formattedPhone = if (cleanDigits.length == 10) "91$cleanDigits" else cleanDigits
        val statusText = when (status) {
            BookingStatus.ACCEPTED -> "CONFIRMED ✅"
            BookingStatus.REJECTED -> "DECLINED ❌"
            BookingStatus.COMPLETED -> "COMPLETED ⭐"
            BookingStatus.CANCELLED -> "CANCELLED"
            BookingStatus.PENDING -> "PENDING"
        }
        val noteLine = if (booking.adminNote.isNotBlank()) "\nNote: ${booking.adminNote}" else ""
        val message = buildString {
            append("Hello ${booking.customerName},\n")
            append("Your BARBER AT HOME appointment (${booking.bookingCode}) is $statusText.\n")
            append("Services: ${booking.serviceNames.joinToString(", ")}\n")
            append("Date & Time: ${booking.appointmentDate} at ${booking.appointmentTime}\n")
            append("Total: ₹${booking.totalPrice}$noteLine\n")
            append("Thank you for choosing Barber At Home!")
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$formattedPhone?text=$encoded")

        val pm = context.packageManager
        val hasWhatsApp = isPackageInstalled(pm, "com.whatsapp") || isPackageInstalled(pm, "com.whatsapp.w4b")
        if (!hasWhatsApp) {
            return WhatsAppLaunchResult.WHATSAPP_NOT_INSTALLED
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            WhatsAppLaunchResult.LAUNCHED_WHATSAPP
        } catch (_: ActivityNotFoundException) {
            WhatsAppLaunchResult.WHATSAPP_NOT_INSTALLED
        }
    }

    fun launchSmsFallback(context: Context, phoneNumber: String, message: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phoneNumber")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return try {
            pm.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareBookingPortal(context: Context, barberName: String) {
        val shareText = buildString {
            append("Book a luxury home haircut & grooming session with $barberName!\n\n")
            append("Available services: Haircut, Beard Trimming, Haircut + Beard Combo, Facial, Hair Wash, Hair Styling, Hair Colour & Head Massage.\n")
            append("Hours: 9:00 AM - 9:00 PM • Delivered to your doorstep.\n")
            append("Open Barber At Home app to reserve your slot.")
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Book $barberName")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Barber At Home Booking")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instant alerts when the barber accepts or rejects your home appointment"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showBookingStatusNotification(
        context: Context,
        notificationIdInt: Int,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureNotificationChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationIdInt,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationIdInt, notification)
    }
}
