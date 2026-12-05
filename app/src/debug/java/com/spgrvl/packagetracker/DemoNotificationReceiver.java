package com.spgrvl.packagetracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/**
 * Debug builds only: posts the app's package update notification for a package already in the database, as the
 * background update would after finding a new event. Lets the store screenshots show a notification for a made-up
 * package:
 * <pre>adb shell am broadcast -f 0x20 -n com.spgrvl.packagetracker.debug/com.spgrvl.packagetracker.DemoNotificationReceiver --es tracking SE000000000GR</pre>
 */
public class DemoNotificationReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String tracking = intent.getStringExtra("tracking");
        if (tracking == null) return;
        PendingResult result = goAsync();
        new Thread(() -> {
            try {
                DatabaseHelper databaseHelper = new DatabaseHelper(context);
                List<TrackingDetailsModel> details = databaseHelper.getTrackingDetails(tracking);
                if (details.isEmpty()) return;
                ArrayList<String> indexEntry = databaseHelper.getIndexEntry(tracking);
                // Same title and text as UpdateTrackingDetails uses
                String customName = indexEntry.get(4);
                String title = customName != null ? customName + " - " + tracking : tracking;
                TrackingDetailsModel latest = details.get(0);
                String place = latest.getPlace();
                String message = place == null || place.isEmpty() ? latest.getStatus()
                        : String.format("%s (%s)", latest.getStatus(), place);
                new UpdateTrackingDetails(tracking, context, false)
                        .sendPackageUpdateNotification(title, message, Integer.parseInt(indexEntry.get(0)), tracking);
            } finally {
                result.finish();
            }
        }).start();
    }
}
