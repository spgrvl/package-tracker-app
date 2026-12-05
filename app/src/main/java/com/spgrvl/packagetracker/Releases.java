package com.spgrvl.packagetracker;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The app's releases as published on GitHub, for the Releases screen. */
public class Releases {
    static final String API_URL = "https://api.github.com/repos/spgrvl/package-tracker-app/releases";
    static final String PAGE_URL = "https://github.com/spgrvl/package-tracker-app/releases";
    /** A released version's Play Store notes in the repo, by fastlane locale (el-GR, en-US) and version code */
    static final String NOTES_URL =
            "https://raw.githubusercontent.com/spgrvl/package-tracker-app/master/fastlane/metadata/android/%s/changelogs/%s.txt";

    /** E.g. "2.6.0 (105)": the version name, then the version code in brackets */
    private static final Pattern VERSION_CODE = Pattern.compile("\\((\\d+)\\)\\s*$");

    static class Release {
        /** The tag, which is the version name, e.g. 2.6.0 */
        final String name;
        /** E.g. 105, or null if the title doesn't show it */
        @Nullable
        final String versionCode;
        final String url;
        /** When it was published, or null if unknown */
        @Nullable
        final Date published;
        /** The notes written on GitHub, used when the Play Store notes can't be found */
        final List<String> gitHubNotes;
        final boolean installed;
        /** The notes shown: the Play Store ones in the app's language, else [gitHubNotes] */
        List<String> notes;

        Release(String name, @Nullable String versionCode, String url, @Nullable Date published,
                List<String> gitHubNotes, boolean installed) {
            this.name = name;
            this.versionCode = versionCode;
            this.url = url;
            this.published = published;
            this.gitHubNotes = gitHubNotes;
            this.installed = installed;
            this.notes = gitHubNotes;
        }
    }

    /**
     * Reads the GitHub API's list of releases, newest first as GitHub returns them, leaving out drafts.
     *
     * @param installedVersion the version name of the installed app, to mark its release
     */
    static List<Release> parse(String json, String installedVersion) throws JSONException {
        JSONArray array = new JSONArray(json);
        List<Release> releases = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject release = array.getJSONObject(i);
            if (release.optBoolean("draft")) continue;
            String tag = release.getString("tag_name");
            releases.add(new Release(
                    tag,
                    versionCode(release.optString("name")),
                    release.optString("html_url", PAGE_URL),
                    parseDate(release.optString("published_at")),
                    WhatsNew.lines(release.isNull("body") ? null : release.optString("body")),
                    tag.equals(installedVersion)));
        }
        return releases;
    }

    /** The version code in a release's title, e.g. "105" in "2.6.0 (105)", or null if there's none. */
    @Nullable
    static String versionCode(@Nullable String title) {
        if (title == null) return null;
        Matcher matcher = VERSION_CODE.matcher(title.trim());
        return matcher.find() ? matcher.group(1) : null;
    }

    /** Parses GitHub's UTC times, e.g. 2026-12-04T17:42:08Z; null if empty or not in that format. */
    @Nullable
    static Date parseDate(@Nullable String date) {
        if (date == null || date.isEmpty()) return null;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return format.parse(date);
        } catch (ParseException e) {
            return null;
        }
    }

    /** The date as shown on the Releases screen, e.g. "Dec 4, 2026" or "4 Δεκ 2026". */
    static String displayDate(Date date, Locale locale, TimeZone timeZone) {
        DateFormat format = DateFormat.getDateInstance(DateFormat.MEDIUM, locale);
        format.setTimeZone(timeZone);
        return format.format(date);
    }

    /** The fastlane locale folder of the Play Store notes for a language from {@link WhatsNew#notesLanguage}. */
    static String notesLocale(String language) {
        return "el".equals(language) ? "el-GR" : "en-US";
    }
}
