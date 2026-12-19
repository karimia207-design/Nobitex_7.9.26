package ir.nobitex.scanner;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.webkit.WebView;
import java.lang.ref.WeakReference;
import android.os.PowerManager;
import android.text.TextUtils;
import android.util.Log;
import org.json.JSONObject;
import org.json.JSONException;

public class MarketMonitorService extends Service {
    public static final String ACTION_STOP = "ir.nobitex.scanner.action.STOP_MARKET_MONITOR";
    private static final String PREFS = "nobitex_background_monitor";
    private static final String KEY_ACTIVE = "active";
    private static final String KEY_USER_STOPPED = "user_stopped";
    private static final int SERVICE_NOTIFICATION_ID = 75801;
    public static final String SERVICE_CHANNEL_ID = "nobitex_background_monitor";
    private static final String CONNECTION_CHANNEL_ID = "nobitex_connection_loss";
    private static final int CONNECTION_NOTIFICATION_ID = 75803;
    public static final String ALERT_CHANNEL_ID = "nobitex_entry_alerts";
    private static volatile MarketMonitorService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wakeLock;
    private long lastHeartbeatAt;
    private volatile boolean started;
    private static WeakReference<WebView> engine = new WeakReference<>(null);
    // WebView and lifecycle callbacks run on the main looper. Invalidate replies
    // from the previous Activity, including callbacks queued before a stop.
    private static final long DETACHED_GRACE = 30_000L;
    private final Runnable stopWithoutEngine = () -> { if (engine.get() == null) stopSelf(); };
    public static void attachEngine(WebView view) {
        boolean changed = engine.get() != view;
        engine = new WeakReference<>(view);
        MarketMonitorService service = instance;
        if (service == null || !service.started) return;
        service.handler.removeCallbacks(service.stopWithoutEngine);
        if (changed) service.invalidatePulse();
        service.handler.removeCallbacks(service.enginePulse);
        service.handler.post(service.enginePulse);
    }
    public static void detachEngine(WebView view) {
        if (engine.get() != view) return;
        engine.clear();
        if (instance != null) {
            instance.invalidatePulse();
            if (instance.started) {
                instance.stale = true;
                instance.releaseWakeLock();
                instance.scheduleDetachedStop();
            }
        }
    }
    private void scheduleDetachedStop() {
        handler.removeCallbacks(stopWithoutEngine);
        handler.postDelayed(stopWithoutEngine, DETACHED_GRACE);
    }
    private static final long PULSE_TIMEOUT = 20_000L;
    private static final long RECOVERY_INTERVAL = 45_000L;
    private static final long STALE_AFTER = 120_000L;
    private long pulseStarted, pulseId, lastRecoveryAt;
    private boolean stale;
    private void invalidatePulse() { pulseId++; pulseStarted = 0; }

    private void acceptStatus(String status) {
        if (!started || instance != this || TextUtils.isEmpty(status)) return;
        lastHeartbeatAt = SystemClock.elapsedRealtime();
        stale = false;
        if (wakeLock == null || !wakeLock.isHeld()) acquireOrRenewWakeLock();
    }

    private final Runnable enginePulse = new Runnable() {
        @Override public void run() {
            if (!started || instance != MarketMonitorService.this) return;
            WebView view = engine.get();
            long now = SystemClock.elapsedRealtime();
            if (view != null && (pulseStarted == 0 || now - pulseStarted >= PULSE_TIMEOUT)) {
                final long id = ++pulseId;
                pulseStarted = now;
                try {
                    if (now - lastHeartbeatAt >= RECOVERY_INTERVAL && now - lastRecoveryAt >= RECOVERY_INTERVAL) {
                        lastRecoveryAt = now;
                        // Resume this WebView only. Do not reload the page or globally resume timers.
                        view.onResume();
                    }
                    view.evaluateJavascript("typeof window.nobitexMonitorPulse==='function' ? window.nobitexMonitorPulse() : null", reply -> {
                        if (!started || instance != MarketMonitorService.this || id != pulseId || engine.get() != view) return;
                        pulseStarted = 0;
                        if (SystemClock.elapsedRealtime() - now >= PULSE_TIMEOUT || reply == null || !reply.startsWith("{")) return;
                        try {
                            JSONObject result = new JSONObject(reply);
                            if (result.optBoolean("running", false)) acceptStatus(result.optString("status", ""));
                        } catch (JSONException error) {
                            Log.w("NobitexMonitor", "Invalid monitor response");
                        }
                    });
                } catch (RuntimeException error) {
                    pulseStarted = 0;
                    Log.w("NobitexMonitor", "WebView pulse failed", error);
                }
            }
            handler.postDelayed(this, 4000L);
        }
    };

    private final Runnable wakeRenewal = new Runnable() {
        @Override public void run() {
            if (!started) return;
            if (engine.get() != null && !stale && SystemClock.elapsedRealtime() - lastHeartbeatAt <= STALE_AFTER) acquireOrRenewWakeLock();
            handler.postDelayed(this, 4 * 60 * 1000L);
        }
    };

    private final Runnable heartbeatWatch = new Runnable() {
        @Override public void run() {
            if (!started) return;
            long age = SystemClock.elapsedRealtime() - lastHeartbeatAt;
            if (age > STALE_AFTER && !stale) {
                stale = true;
                // A late WebView reply is not evidence of network loss.
                releaseWakeLock();
            }
            handler.postDelayed(this, 30_000L);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        createChannels(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_USER_STOPPED, true)
                .putBoolean(KEY_ACTIVE, false)
                .apply();
            started = false;
            invalidatePulse();
            handler.removeCallbacksAndMessages(null);
            releaseWakeLock();
            WebView view = engine.get();
            if (view != null) {
                try { view.evaluateJavascript("window.dispatchEvent(new Event('nobitex:monitorStopped'))", null); }
                catch (RuntimeException error) { Log.w("NobitexMonitor", "Stop callback failed", error); }
            }
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            invalidatePulse();
            stale = false;
            lastRecoveryAt = lastHeartbeatAt = SystemClock.elapsedRealtime();
            Notification notification = buildServiceNotification();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(SERVICE_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(SERVICE_NOTIFICATION_ID, notification);
            }
            started = true;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_ACTIVE, true)
                .putBoolean(KEY_USER_STOPPED, false)
                .apply();
            if (engine.get() != null) acquireOrRenewWakeLock();
            else scheduleDetachedStop();
            handler.removeCallbacks(wakeRenewal);
            handler.removeCallbacks(heartbeatWatch);
            handler.removeCallbacks(enginePulse);
            handler.postDelayed(enginePulse, 4000L);
            handler.postDelayed(wakeRenewal, 4 * 60 * 1000L);
            handler.postDelayed(heartbeatWatch, 30_000L);
        } catch (Exception error) {
            started = false;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_ACTIVE, false).apply();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
            SERVICE_CHANNEL_ID, "پایش پس‌زمینه نوبیتکس", NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription("نشان ثابت و بی‌صدای سرویس؛ مستقل از اعلان تأیید ورود");
        channel.setShowBadge(false);
        channel.setSound(null, null);
        channel.enableVibration(false);
        manager.createNotificationChannel(channel);
        manager.cancel("nobitex-connection", CONNECTION_NOTIFICATION_ID);
        if (manager.getNotificationChannel(CONNECTION_CHANNEL_ID) != null) manager.deleteNotificationChannel(CONNECTION_CHANNEL_ID);
        createAlertChannel(context);
    }

    public static void createAlertChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(ALERT_CHANNEL_ID) != null) return;
        NotificationChannel channel = new NotificationChannel(
            ALERT_CHANNEL_ID, "هشدار موقعیت ورود", NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription("هشدار هنگام تأیید کامل شروط و ماشه ورود سامانه");
        channel.enableVibration(true);
        channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
        manager.createNotificationChannel(channel);
    }

    private Notification buildServiceNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 7580, open,
            PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag());
        Intent stop = new Intent(this, MarketMonitorService.class).setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(this, 7581, stop,
            PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag());
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, SERVICE_CHANNEL_ID)
            : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("پایش پس‌زمینه نوبیتکس")
            .setContentText("برای مدیریت پایش، برنامه را باز کنید.")
            .setShowWhen(false)
            .setPriority(Notification.PRIORITY_LOW)
            .setSound(null)
            .setDefaults(0)
            .setContentIntent(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "توقف پایش", stopPending);
        return builder.build();
    }

    private int immutableFlag() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private void acquireOrRenewWakeLock() {
        try {
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            if (power == null) return;
            if (wakeLock == null) {
                wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, getPackageName() + ":MarketMonitor");
                wakeLock.setReferenceCounted(false);
            }
            if (!wakeLock.isHeld()) wakeLock.acquire(5 * 60 * 1000L);
            else {
                wakeLock.release();
                wakeLock.acquire(5 * 60 * 1000L);
            }
        } catch (Exception error) {
            Log.w("NobitexMonitor", "WakeLock acquire/renew failed", error);
        }
    }

    private void releaseWakeLock() {
        try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }
        catch (Exception error) {
            Log.w("NobitexMonitor", "WakeLock release failed", error);
        }
    }

    public static boolean isRunning() {
        MarketMonitorService service = instance;
        return service != null && service.started;
    }

    public static boolean wasStoppedByUser(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_USER_STOPPED, false);
    }

    public static void updateStatus(String value) {
        MarketMonitorService service = instance;
        if (service == null || !service.started) return;
        final long received = SystemClock.elapsedRealtime();
        service.handler.post(() -> {
            if (received >= service.lastHeartbeatAt && SystemClock.elapsedRealtime() - received < PULSE_TIMEOUT) {
                service.acceptStatus(value);
            }
        });
    }

    public static final String EXTRA_ENTRY_SYMBOL = "ir.nobitex.scanner.ENTRY_SYMBOL";
    public static final String ACTION_ENTRY = "ir.nobitex.scanner.OPEN_ENTRY.";

    public static String entryChannelStatus(Context context) {
        createAlertChannel(context);
        if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return "permission";
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return "unavailable";
        if(Build.VERSION.SDK_INT>=24&&!manager.areNotificationsEnabled())return "permission";
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel entry=manager.getNotificationChannel(ALERT_CHANNEL_ID);
            if(entry==null||entry.getImportance()==NotificationManager.IMPORTANCE_NONE)return "channel";
            if(entry.getImportance()<NotificationManager.IMPORTANCE_HIGH||entry.getSound()==null)return "quiet";
        }
        return "enabled";
    }

    public static String postEntryNotification(Context context, String title, String body, String tag, String symbol, boolean confirmed) {
        if (!confirmed) return "unconfirmed";
        createAlertChannel(context);
        if (Build.VERSION.SDK_INT >= 33
            && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return "permission";
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return "unavailable";
        if (Build.VERSION.SDK_INT >= 24 && !manager.areNotificationsEnabled()) return "permission";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel entry = manager.getNotificationChannel(ALERT_CHANNEL_ID);
            if (entry == null || entry.getImportance() == NotificationManager.IMPORTANCE_NONE) return "channel";
        }
        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        // PendingIntent identity ignores extras. Distinct actions prevent one alert from
        // overwriting another's destination when multiple alerts are still visible.
        String key = TextUtils.isEmpty(tag) ? Long.toString(System.currentTimeMillis()) : tag;
        if (symbol != null && symbol.matches("[A-Z0-9]{1,24}USDT")) {
            open.setAction(ACTION_ENTRY + symbol + "." + key);
            open.putExtra(EXTRA_ENTRY_SYMBOL, symbol);
        }
        PendingIntent content = PendingIntent.getActivity(context, 7582, open,
            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, ALERT_CHANNEL_ID)
            : new Notification.Builder(context);
        if (symbol == null || !symbol.matches("[A-Z0-9]{1,24}USDT") || TextUtils.isEmpty(tag)) return "unconfirmed";
        builder.setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setColor(0xff008577)
            .setContentTitle("تأیید موقعیت ورود دریافت شد")
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(content)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);
        manager.notify("nobitex-entry:" + key, 7582, builder.build());
        return "posted"; // Accepted by NotificationManager, not proof of user visibility.
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        // Removing Recents is not the notification's explicit Stop action.
        // No engine is started without an attached WebView.
        super.onTaskRemoved(rootIntent);
        if (started && engine.get() == null) scheduleDetachedStop();
    }

    @Override public void onDestroy() {
        started = false;
        handler.removeCallbacksAndMessages(null);
        releaseWakeLock();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_ACTIVE, false).apply();
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
