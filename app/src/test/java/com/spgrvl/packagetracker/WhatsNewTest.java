package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class WhatsNewTest {
    private static final List<Integer> AVAILABLE = Arrays.asList(95, 104, 100, 105, 102);

    @Test
    public void showsTheUnseenVersionsNewestFirst() {
        assertEquals(Arrays.asList(105, 104), WhatsNew.versionsToShow(AVAILABLE, 102, 105, true));
    }

    @Test
    public void showsNothingWhenTheCurrentVersionWasSeen() {
        assertEquals(Collections.emptyList(), WhatsNew.versionsToShow(AVAILABLE, 105, 105, true));
    }

    @Test
    public void ignoresNotesOfNewerVersions() {
        assertEquals(Collections.singletonList(104), WhatsNew.versionsToShow(AVAILABLE, 102, 104, true));
    }

    @Test
    public void showsNothingOnAFreshInstall() {
        assertEquals(Collections.emptyList(), WhatsNew.versionsToShow(AVAILABLE, null, 105, false));
    }

    @Test
    public void showsOnlyTheLatestNotesAfterAnUpdateFromAVersionThatDidntRecordThem() {
        assertEquals(Collections.singletonList(105), WhatsNew.versionsToShow(AVAILABLE, null, 105, true));
    }

    @Test
    public void showsNothingWithoutNotes() {
        assertEquals(Collections.emptyList(), WhatsNew.versionsToShow(Collections.emptyList(), null, 106, true));
    }

    @Test
    public void linesDropBulletsAndEmptyLines() {
        assertEquals(Arrays.asList("New courier: Example Courier", "Bug fixes"),
                WhatsNew.lines("• New courier: Example Courier\r\n\n•Bug fixes\n"));
    }

    @Test
    public void linesReadGitHubMarkdownBullets() {
        assertEquals(Arrays.asList("First", "Second"), WhatsNew.lines("- First\n* Second"));
    }

    @Test
    public void linesKeepHyphensInsideText() {
        assertEquals(Collections.singletonList("Pack-Man Courier - faster"),
                WhatsNew.lines("Pack-Man Courier - faster"));
    }

    @Test
    public void linesOfNothingAreEmpty() {
        assertEquals(Collections.emptyList(), WhatsNew.lines(null));
    }

    @Test
    public void bulletsPutOneLinePerBullet() {
        assertEquals("• First\n• Second", WhatsNew.bullets(Arrays.asList("First", "Second")));
    }
}
