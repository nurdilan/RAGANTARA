package id.ragantara

import android.annotation.SuppressLint
import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.flow.MutableStateFlow

enum class State { IDLE, RECORDING, PAUSED }

class RecordingService : Service() {
    companion object {
        val state = MutableStateFlow(State.IDLE)
        val points = MutableStateFlow<List<Point>>(emptyList())
    }
    private var segment = 0
    private val client by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val callback = object : LocationCallback() {
        override fun onLocationResult(r: LocationResult) {
            if (state.value != State.RECORDING) return
            for (l in r.locations) {
                val p = Point(l.time, l.latitude, l.longitude, l.accuracy, segment)
                Store.append(Store.current(filesDir), p)
                points.value = points.value + p
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "start" -> {
                getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel("rec", getString(R.string.recording), NotificationManager.IMPORTANCE_LOW))
                val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                val note = NotificationCompat.Builder(this, "rec")
                    .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setContentTitle(getString(R.string.recording))
                    .setContentIntent(open).setOngoing(true).build()
                ServiceCompat.startForeground(this, 1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                Store.current(filesDir).delete()
                points.value = emptyList()
                segment = 0
                state.value = State.RECORDING
                val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000).build()
                client.requestLocationUpdates(req, callback, Looper.getMainLooper())
            }
            "pause" -> state.value = State.PAUSED
            "resume" -> { segment++; state.value = State.RECORDING }
            "stop" -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        client.removeLocationUpdates(callback)
        state.value = State.IDLE
    }
}
