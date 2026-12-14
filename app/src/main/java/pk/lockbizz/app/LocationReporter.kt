package pk.lockbizz.app

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/** Only runs after the customer accepted the visible disclosure (consentAccepted). */
object LocationReporter {
    private var lastFix: Pair<Double, Double>? = null
    fun last(ctx: Context) = if (SecureStore(ctx).consentAccepted) lastFix else null

    @SuppressLint("MissingPermission")
    fun reportNow(ctx: Context) {
        if (!SecureStore(ctx).consentAccepted) return
        LocationServices.getFusedLocationProviderClient(ctx)
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { l -> l ?: return@addOnSuccessListener
                lastFix = l.latitude to l.longitude
                EventQueue.add(ctx, "location", mapOf("lat" to l.latitude, "lng" to l.longitude, "acc" to l.accuracy))
            }
    }
}
