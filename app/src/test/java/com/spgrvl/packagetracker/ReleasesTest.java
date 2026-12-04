package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class ReleasesTest {
    private static final String JSON = "["
            + "{\"tag_name\":\"2.7.0\",\"name\":\"2.7.0 (106)\",\"draft\":false,"
            + "\"html_url\":\"https://github.com/spgrvl/package-tracker-app/releases/tag/2.7.0\","
            + "\"published_at\":\"2026-12-20T22:30:00Z\",\"body\":\"- What's new after updates\\n- Releases screen\"},"
            + "{\"tag_name\":\"2.8.0\",\"name\":\"2.8.0 (107)\",\"draft\":true,"
            + "\"html_url\":\"https://github.com/spgrvl/package-tracker-app/releases/tag/untagged\","
            + "\"published_at\":null,\"body\":\"- Draft\"},"
            + "{\"tag_name\":\"2.6.0\",\"name\":\"Old title\",\"draft\":false,"
            + "\"html_url\":\"https://github.com/spgrvl/package-tracker-app/releases/tag/2.6.0\","
            + "\"published_at\":\"2026-12-10T10:00:00Z\",\"body\":null}"
            + "]";

    @Test
    public void parseLeavesOutDraftsAndKeepsGitHubsOrder() throws Exception {
        List<Releases.Release> releases = Releases.parse(JSON, "2.6.0");
        assertEquals(2, releases.size());
        assertEquals("2.7.0", releases.get(0).name);
        assertEquals("2.6.0", releases.get(1).name);
    }

    @Test
    public void parseReadsTheReleaseDetails() throws Exception {
        Releases.Release release = Releases.parse(JSON, "2.6.0").get(0);
        assertEquals("106", release.versionCode);
        assertEquals("https://github.com/spgrvl/package-tracker-app/releases/tag/2.7.0", release.url);
        assertEquals(Arrays.asList("What's new after updates", "Releases screen"), release.notes);
        assertEquals("Dec 21, 2026",
                Releases.displayDate(release.published, Locale.US, TimeZone.getTimeZone("Europe/Athens")));
        assertFalse(release.installed);
    }

    @Test
    public void parseMarksTheInstalledVersion() throws Exception {
        Releases.Release release = Releases.parse(JSON, "2.6.0").get(1);
        assertTrue(release.installed);
        assertNull(release.versionCode);
        assertTrue(release.notes.isEmpty());
    }

    @Test
    public void versionCodeIsReadFromTheEndOfTheTitle() {
        assertEquals("105", Releases.versionCode("2.6.0 (105)"));
        assertEquals("105", Releases.versionCode(" 2.6.0 (105) "));
        assertNull(Releases.versionCode("2.6.0"));
        assertNull(Releases.versionCode(null));
    }

    @Test
    public void datesThatArentGitHubsFormatAreUnknown() {
        assertNull(Releases.parseDate(""));
        assertNull(Releases.parseDate("yesterday"));
    }

    @Test
    public void notesLocaleIsTheFastlaneFolder() {
        assertEquals("el-GR", Releases.notesLocale("el"));
        assertEquals("en-US", Releases.notesLocale("en"));
    }

    @Test
    public void privacyPolicyOpensAtTheGreekSectionInGreek() {
        assertEquals("https://github.com/spgrvl/package-tracker-app/blob/master/PRIVACY.md",
                SettingsFragment.privacyPolicyUrl("en"));
        assertEquals("https://github.com/spgrvl/package-tracker-app/blob/master/PRIVACY.md#"
                        + "%CF%80%CE%BF%CE%BB%CE%B9%CF%84%CE%B9%CE%BA%CE%AE-%CE%B1%CF%80%CE%BF%CF%81%CF%81%CE%AE"
                        + "%CF%84%CE%BF%CF%85-%CF%84%CE%BF%CF%85-%CE%B1%CE%BD%CE%B9%CF%87%CE%BD%CE%B5%CF%85%CF%84"
                        + "%CE%AE-%CF%80%CE%B1%CE%BA%CE%AD%CF%84%CF%89%CE%BD",
                SettingsFragment.privacyPolicyUrl("el"));
    }
}
