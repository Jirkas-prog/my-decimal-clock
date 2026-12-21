package io.github.jirkasprog.mydecimalclock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/** User-started live widget updates. There are no wake locks, alarms or polling while asleep. */
public final class LiveService extends Service {
    private static final String CHANNEL = "decimal_clock_live";
    private static final int NOTICE = 2026;
    private static final String STOP = "io.github.jirkasprog.mydecimalclock.STOP";

    // Activity, provider and service share the application's main process and main thread.
    private static LiveService instance;
    private static boolean requested;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private boolean registered;
    private boolean notificationCs;
    private ClockWidget.Session session;

    public static boolean running(Context context) {
        return requested;
    }

    static boolean active() {
        return requested && instance != null;
    }

    public static boolean start(Context c) {
        if (!ClockWidget.installed(c)) return false;
        if (requested) return true;
        Intent intent = new Intent(c, LiveService.class);
        try {
            requested = (Build.VERSION.SDK_INT >= 26
                    ? c.startForegroundService(intent) : c.startService(intent)) != null;
            return requested;
        } catch (IllegalStateException | SecurityException denied) {
            requested = false;
            return false;
        }
    }

    public static void stop(Context c) {
        requested = false;
        c.stopService(new Intent(c, LiveService.class));
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            timer.removeCallbacks(this);
            if (!active() || !getSystemService(PowerManager.class).isInteractive()) return;
            if (session == null) session = new ClockWidget.Session(LiveService.this);
            long uptime = SystemClock.uptimeMillis();
            DecimalTime time = ClockWidget.now(LiveService.this);
            long next = session.update(time, true);
            if (next == 0) {
                requested = false;
                stopSelf();
                return;
            }
            // Anchor to the sampled wall clock, not the previous callback or render duration.
            timer.postAtTime(this, uptime + next);
        }
    };

    private final BroadcastReceiver display = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            session = null;
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) timer.removeCallbacks(tick);
            else tick.run();
        }
    };

    static boolean resync() {
        if (!active()) return false;
        LiveService service = instance;
        if (service.notificationCs != Prefs.cs(service)) {
            service.getSystemService(NotificationManager.class).notify(NOTICE, service.notification());
        }
        service.session = null;
        service.tick.run();
        return true;
    }

    private Notification notification() {
        boolean cs = notificationCs = Prefs.cs(this);
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    cs ? "Živé hodiny na ploše" : "Live home screen clock",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            builder = new Notification.Builder(this, CHANNEL);
        } else {
            builder = new Notification.Builder(this).setPriority(Notification.PRIORITY_LOW);
        }
        PendingIntent stop = PendingIntent.getService(this, 13,
                new Intent(this, LiveService.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return builder.setSmallIcon(R.drawable.widget_notification)
                .setColor(0xFF61E5D2)
                .setContentTitle("My Decimal Clock")
                .setContentText(cs ? "Widget se aktualizuje při zapnuté obrazovce."
                        : "The widget updates while the screen is on.")
                .setContentIntent(ClockWidget.open(this, true))
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,
                        cs ? "Zastavit" : "Stop", stop).build())
                .setShowWhen(false).setOnlyAlertOnce(true).setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE).build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            requested = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTICE, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTICE, notification());
            }
        } catch (IllegalStateException | SecurityException denied) {
            requested = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!ClockWidget.installed(this)) {
            requested = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!registered) {
            IntentFilter actions = new IntentFilter(Intent.ACTION_SCREEN_ON);
            actions.addAction(Intent.ACTION_SCREEN_OFF);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(display, actions, RECEIVER_NOT_EXPORTED);
            else registerReceiver(display, actions);
            registered = true;
        }
        requested = true;
        instance = this;
        session = null;
        tick.run();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        timer.removeCallbacks(tick);
        if (registered) unregisterReceiver(display);
        instance = null;
        requested = false;
        stopForeground(true);
        ClockWidget.refresh(this);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
