package io.github.jirkasprog.mydecimalclock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/** A home screen clock. Outside live mode, make the time of the snapshot explicit. */
public class ClockWidget extends AppWidgetProvider {
    private static final String REFRESH = "io.github.jirkasprog.mydecimalclock.REFRESH";

    private static int[] ids(Context c, Class<? extends ClockWidget> type) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, type));
    }

    public static boolean installed(Context c) {
        return installed(c, ClockWidget.class) || installed(c, DecimalWidget.class) || dualInstalled(c);
    }

    public static boolean installed(Context c, Class<? extends ClockWidget> type) {
        return ids(c, type).length != 0;
    }

    public static boolean dualInstalled(Context c) {
        return installed(c, DualWidget.class);
    }

    static DecimalTime now(Context c) {
        return DecimalTime.at(System.currentTimeMillis(), Prefs.tenHours(c));
    }

    public static void refresh(Context c) {
        if (!LiveService.resync()) {
            new Session(c).update(now(c), false);
        }
    }

    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (REFRESH.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_LOCALE_CHANGED.equals(action)) {
            refresh(c);
        } else {
            super.onReceive(c, intent);
        }
    }

    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] widgetIds) {
        refresh(c);
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int widgetId, Bundle options) {
        refresh(c);
    }

    @Override public void onDisabled(Context c) {
        // Android calls this per provider, not when the final widget of the app disappears.
        if (!installed(c)) LiveService.stop(c);
        else LiveService.resync();
    }

    @Override public void onDeleted(Context c, int[] widgetIds) {
        LiveService.resync();
    }

    static PendingIntent open(Context c, boolean settings) {
        Intent launch = new Intent(c, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("widget_settings", settings);
        return PendingIntent.getActivity(c, settings ? 11 : 10, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent refreshIntent(Context c) {
        return PendingIntent.getBroadcast(c, 12,
                new Intent(c, ClockWidget.class).setAction(REFRESH).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** One set of provider IDs per live session. Add, remove and resize events rebuild it. */
    static final class Session {
        private final Context c;
        private final AppWidgetManager manager;
        private final int[] digital, single, dual;
        private final boolean halfDay;
        private final int px;
        private int lastTick = -1;
        private long lastSecond = -1;

        Session(Context c) {
            this.c = c;
            manager = AppWidgetManager.getInstance(c);
            digital = ids(c, ClockWidget.class);
            single = ids(c, DecimalWidget.class);
            dual = ids(c, DualWidget.class);
            halfDay = Prefs.halfDay(c);
            DisplayMetrics dm = c.getResources().getDisplayMetrics();
            // Both ARGB faces stay below 720 kB, even on a large high-density screen.
            int safe = (int) Math.sqrt(0.52 * dm.widthPixels * dm.heightPixels);
            px = Math.max(64, Math.min(Math.min(safe, 300), Math.round(dm.density * 180)));
        }

        /** Return the next wall-clock boundary in milliseconds, or zero when no widget remains. */
        long update(DecimalTime time, boolean live) {
            if (digital.length + single.length + dual.length == 0) return 0;
            boolean first = lastTick < 0;
            boolean decimalChanged = lastTick != time.ticks;
            boolean secondChanged = lastSecond != time.dayMillis / 1000;
            lastTick = time.ticks;
            lastSecond = time.dayMillis / 1000;
            if (decimalChanged) renderDigital(c, digital, time, live);
            Bitmap decimal = null;
            if (decimalChanged && (single.length != 0 || dual.length != 0)) {
                decimal = DialRenderer.widget(time, true, halfDay, px);
            }
            if (single.length != 0 && decimalChanged) {
                RemoteViews v = faces(time, false, live);
                decimalFace(v, decimal, time);
                manager.updateAppWidget(single, v);
            }
            if (dual.length != 0 && (decimalChanged || secondChanged)) {
                boolean full = first || (decimalChanged && secondChanged);
                RemoteViews v = full ? faces(time, true, live)
                        : new RemoteViews(c.getPackageName(), R.layout.widget_dials);
                if (decimalChanged) decimalFace(v, decimal, time);
                if (secondChanged) {
                    v.setImageViewBitmap(R.id.widget_standard_dial,
                            DialRenderer.widget(time, false, halfDay, px));
                    String standard = time.standardText();
                    v.setTextViewText(R.id.widget_standard_readout, standard);
                    v.setContentDescription(R.id.widget_standard_readout,
                            (Prefs.cs(c) ? "Běžný čas " : "Standard time ") + standard);
                }
                // A wall-second change sends only the right face and its matching readout.
                if (full) manager.updateAppWidget(dual, v);
                else manager.partiallyUpdateAppWidget(dual, v);
            }
            return dual.length == 0 ? time.delayMillis()
                    : Math.min(time.delayMillis(), 1000 - time.dayMillis % 1000);
        }

        private void decimalFace(RemoteViews v, Bitmap face, DecimalTime time) {
            v.setImageViewBitmap(R.id.widget_decimal_dial, face);
            String label = time.decimalText();
            v.setTextViewText(R.id.widget_decimal_readout, label);
            v.setContentDescription(R.id.widget_decimal_readout,
                    (Prefs.cs(c) ? "Dekadický čas " : "Decimal time ") + label);
        }

        private RemoteViews faces(DecimalTime time, boolean both, boolean live) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_dials);
            v.setViewVisibility(R.id.widget_right, both ? View.VISIBLE : View.GONE);
            v.setViewVisibility(R.id.widget_snapshot_control, live ? View.GONE : View.VISIBLE);
            v.setOnClickPendingIntent(android.R.id.background, open(c, !live));
            if (!live) {
                boolean cs = Prefs.cs(c);
                v.setTextViewText(R.id.widget_stamp, (cs ? "Snímek " : "Snapshot ")
                        + time.standardText().substring(0, 5));
                v.setContentDescription(R.id.widget_snapshot_control, cs ? "Obnovit čas" : "Refresh time");
                v.setOnClickPendingIntent(R.id.widget_snapshot_control, refreshIntent(c));
            }
            return v;
        }
    }

    private static void renderDigital(Context c, int[] widgetIds, DecimalTime time, boolean live) {
        if (widgetIds.length == 0) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        boolean cs = Prefs.cs(c);
        String scale = time.tenHours ? "10 × 10 × 10" : "100 × 10 × 10";
        String decimal = time.decimalText();
        String standard = time.standardText().substring(0, 5);
        PendingIntent open = open(c, !live);
        PendingIntent refresh = refreshIntent(c);
        for (int id : widgetIds) {
            Bundle options = manager.getAppWidgetOptions(id);
            int width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180);
            int height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 48);
            boolean large = width >= (live ? 155 : 198) && height >= 90;
            RemoteViews view = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
            view.setTextViewText(R.id.widget_decimal, decimal);
            view.setTextViewText(R.id.widget_brand, scale);
            view.setViewVisibility(R.id.widget_brand, large ? View.VISIBLE : View.GONE);
            view.setViewVisibility(R.id.widget_snapshot, live ? View.GONE : View.VISIBLE);
            view.setViewVisibility(R.id.widget_standard, live ? View.VISIBLE : View.GONE);
            view.setViewVisibility(R.id.widget_update, live ? View.GONE : View.VISIBLE);
            view.setTextViewText(R.id.widget_snapshot, (cs ? "v " : "at ") + standard);
            if (Build.VERSION.SDK_INT < 26) {
                int room = Math.min((width - (live ? 12 : 52)) / 3, (height - (large ? 41 : 21)) * 4 / 5);
                view.setTextViewTextSize(R.id.widget_decimal, TypedValue.COMPLEX_UNIT_DIP,
                        Math.max(12, Math.min(68, room)));
            }
            view.setOnClickPendingIntent(android.R.id.background, open);
            view.setOnClickPendingIntent(R.id.widget_update, refresh);
            view.setContentDescription(R.id.widget_update, cs ? "Obnovit čas" : "Refresh time");
            view.setContentDescription(R.id.widget_decimal, decimal + ". " + (live
                    ? (cs ? "Otevřít hodiny" : "Open clock")
                    : (cs ? "Otevřít nastavení widgetu" : "Open widget settings")));
            manager.updateAppWidget(id, view);
        }
    }
}
