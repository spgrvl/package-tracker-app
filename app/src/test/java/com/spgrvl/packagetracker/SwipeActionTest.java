package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SwipeActionTest {
    private static final boolean[] BOTH = {true, false};

    @Test
    public void everySettingHasItsActionAndName() {
        for (boolean completed : BOTH) {
            String name = completed ? "swipe_completed_pref" : "swipe_active_pref";
            String[] values = StringResources.load("values").array(name + "_values");
            for (String value : values) {
                // With either direction's default, so a fallback can't pass for the right action
                assertEquals(value, SwipeAction.fromValue(value, true, completed).value);
                assertEquals(value, SwipeAction.fromValue(value, false, completed).value);
            }
            // All of them except moving to the tab the package is already in
            assertEquals(SwipeAction.values().length - 1, values.length);
            assertEquals(values.length, StringResources.load("values").array(name + "_entries").length);
        }
    }

    @Test
    public void unknownSettingsUseTheDefault() {
        assertEquals(SwipeAction.READ, SwipeAction.fromValue(null, true, false));
        assertEquals(SwipeAction.COMPLETE, SwipeAction.fromValue("other", false, false));
        assertEquals(SwipeAction.ACTIVATE, SwipeAction.fromValue(null, true, true));
        assertEquals(SwipeAction.DELETE, SwipeAction.fromValue("other", false, true));
    }

    @Test
    public void packagesCannotMoveToTheTabTheyAreIn() {
        assertEquals(SwipeAction.READ, SwipeAction.fromValue("activate", true, false));
        assertEquals(SwipeAction.DELETE, SwipeAction.fromValue("complete", false, true));
    }

    @Test
    public void settingsScreenShowsTheSameDefaults() throws Exception {
        String xml = new String(Files.readAllBytes(new File("src/main/res/xml/preferences.xml").toPath()), StandardCharsets.UTF_8);
        for (boolean right : BOTH) {
            for (boolean completed : BOTH) {
                String key = SwipeAction.key(right, completed);
                Matcher matcher = Pattern.compile("defaultValue=\"(\\w+)\"[^>]*key=\"" + key + "\"").matcher(xml);
                assertTrue(key, matcher.find());
                assertEquals(key, SwipeAction.defaultFor(right, completed).value, matcher.group(1));
            }
        }
    }
}
