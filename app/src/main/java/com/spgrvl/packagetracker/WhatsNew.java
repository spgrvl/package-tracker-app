package com.spgrvl.packagetracker;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Shows the release notes of the versions the user hasn't seen yet, once, after the app is updated. The notes are
 * the Play Store ones, bundled as assets whatsnew/{el,en}/<version code>.txt by the whatsNewAssets Gradle task.
 */
public class WhatsNew {
    static final String ASSETS_FOLDER = "whatsnew";
    static final String PREF_LAST_SEEN = "whats_new_last_seen_version";

    /**
     * Which versions' notes to show, newest first.
     *
     * @param available version codes that have notes in the app
     * @param lastSeen  the version whose notes the user last saw, or null if the app hasn't recorded one yet
     * @param current   this app's version code
     * @param updated   whether this install was updated from an older version, rather than freshly installed
     */
    static List<Integer> versionsToShow(Collection<Integer> available, @Nullable Integer lastSeen, int current,
                                        boolean updated) {
        List<Integer> older = new ArrayList<>();
        for (int version : available) {
            if (version <= current) older.add(version);
        }
        older.sort(Collections.reverseOrder());
        if (lastSeen != null) {
            List<Integer> unseen = new ArrayList<>();
            for (int version : older) {
                if (version > lastSeen) unseen.add(version);
            }
            return unseen;
        }
        // A fresh install has nothing new to show
        if (!updated) return new ArrayList<>();
        // Updated from a version that didn't record what the user saw: show only the latest notes
        return older.isEmpty() ? older : new ArrayList<>(older.subList(0, 1));
    }

    /** The lines of notes written as "• " (or "- ") bullets, without the bullets or empty lines. */
    static List<String> lines(@Nullable String text) {
        List<String> lines = new ArrayList<>();
        if (text == null) return lines;
        for (String line : text.split("\\r?\\n")) {
            line = line.trim();
            if (line.startsWith("•") || line.startsWith("- ") || line.startsWith("* ")) {
                line = line.substring(1).trim();
            }
            if (!line.isEmpty()) lines.add(line);
        }
        return lines;
    }

    /** The lines as "• " bullets, one per line. */
    static String bullets(List<String> lines) {
        StringBuilder text = new StringBuilder();
        for (String line : lines) {
            if (text.length() > 0) text.append('\n');
            text.append("• ").append(line);
        }
        return text.toString();
    }

    /** The language of the bundled notes that matches the app's language: "el" for Greek, otherwise "en". */
    static String notesLanguage(Context context) {
        String language = context.getResources().getConfiguration().getLocales().get(0).getLanguage();
        return "el".equals(language) ? "el" : "en";
    }

    /** The notes of a version bundled in the app, in the app's language, or null if there are none. */
    @Nullable
    static String bundledNotes(Context context, String versionCode) {
        String path = ASSETS_FOLDER + "/" + notesLanguage(context) + "/" + versionCode + ".txt";
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open(path), StandardCharsets.UTF_8))) {
            StringBuilder text = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) text.append(line).append('\n');
            return text.toString();
        } catch (IOException e) {
            return null;
        }
    }

    private static List<Integer> bundledVersions(Context context) {
        List<Integer> versions = new ArrayList<>();
        try {
            String[] files = context.getAssets().list(ASSETS_FOLDER + "/" + notesLanguage(context));
            if (files == null) return versions;
            for (String file : files) {
                if (file.matches("\\d+\\.txt")) versions.add(Integer.parseInt(file.replace(".txt", "")));
            }
        } catch (IOException | NumberFormatException ignored) {
        }
        return versions;
    }

    /** Shows the notes of the versions the user hasn't seen yet, if any, and remembers that they have seen them. */
    static void showIfNeeded(Activity activity) {
        PackageInfo info;
        try {
            info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            return;
        }
        int current = (int) PackageInfoCompat.getLongVersionCode(info);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        Integer lastSeen = prefs.contains(PREF_LAST_SEEN) ? prefs.getInt(PREF_LAST_SEEN, 0) : null;
        if (lastSeen != null && lastSeen >= current) return;

        List<Integer> versions = versionsToShow(bundledVersions(activity), lastSeen, current,
                info.lastUpdateTime > info.firstInstallTime);
        // Shown once, even if the app is closed without dismissing it
        prefs.edit().putInt(PREF_LAST_SEEN, current).apply();

        StringBuilder message = new StringBuilder();
        for (int version : versions) {
            List<String> lines = lines(bundledNotes(activity, String.valueOf(version)));
            if (lines.isEmpty()) continue;
            if (message.length() > 0) message.append("\n\n");
            message.append(bullets(lines));
        }
        if (message.length() == 0) return;

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.whats_new)
                .setMessage(message)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.all_releases,
                        (dialog, which) -> activity.startActivity(new Intent(activity, ReleasesActivity.class)))
                .show();
    }
}
