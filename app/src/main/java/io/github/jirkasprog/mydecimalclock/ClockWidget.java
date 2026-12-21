package io.github.jirkasprog.mydecimalclock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/** A home screen clock. Outside live mode, make the time of the snapshot explicit. */
public final class ClockWidget extends AppWidgetProvider {
    private static final String REFRESH = "io.github.jirkasprog.mydecimalclock.REFRESH";

    private static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, ClockWidget.class));
    }

    public static boolean installed(Context c) {
        return ids(c).length != 0;
    }

    static DecimalTime now(Context c) {
        return DecimalTime.at(System.currentTimeMillis(), Prefs.tenHours(c));
    }

    public static void refresh(Context c) {
        if (!LiveService.resync()) {
            render(c, ids(c), now(c), false);
        }
    }

    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (REFRESH.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_LOCALE_CHANGED.equals(action)) {
            refresh(c);
        } else {
            super.onReceive(c, intent);
        }
    }

    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] widgetIds) {
        render(c, widgetIds, now(c), LiveService.active());
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int widgetId, Bundle options) {
        render(c, new int[] { widgetId }, now(c), LiveService.active());
    }

    @Override public void onDisabled(Context c) {
        LiveService.stop(c);
    }

    static boolean tick(Context c, DecimalTime time) {
        int[] widgets = ids(c);
        if (widgets.length == 0) return false;
        render(c, widgets, time, true);
        return true;
    }

    static PendingIntent open(Context c, boolean settings) {
        Intent launch = new Intent(c, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("widget_settings", settings);
        return PendingIntent.getActivity(c, settings ? 11 : 10, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void render(Context c, int[] widgetIds, DecimalTime time, boolean live) {
        if (widgetIds.length == 0) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        boolean cs = Prefs.cs(c);
        String scale = time.tenHours ? "10 × 10 × 10" : "100 × 10 × 10";
        String decimal = time.decimalText();
        String standard = time.standardText().substring(0, 5);
        PendingIntent open = open(c, !live);
        PendingIntent refresh = PendingIntent.getBroadcast(c, 12,
                new Intent(c, ClockWidget.class).setAction(REFRESH).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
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
