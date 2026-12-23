package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class CarriersTest {

    private static String source(String path) throws IOException {
        // Unit tests run with the module directory as the working directory
        return new String(Files.readAllBytes(Paths.get("src/main/" + path)), StandardCharsets.UTF_8);
    }

    @Test
    public void everyChoosableCarrierCanBeTracked() throws IOException {
        String tracker = source("java/com/spgrvl/packagetracker/UpdateTrackingDetails.java");
        for (String key : Carriers.KEYS) {
            assertTrue("No tracker case for " + key, tracker.contains("case \"" + key + "\":"));
        }
    }

    @Test
    public void everyChoosableCarrierHasANameInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            StringResources strings = StringResources.load(valuesDir);
            for (String key : Carriers.KEYS) {
                assertTrue("No " + valuesDir + " string for " + key, strings.stringsWithPrefix(key).containsKey(key));
            }
        }
    }

    @Test
    public void everyChoosableCarrierNameSurvivesResourceShrinking() throws IOException {
        // Picker labels are looked up by name, which the resource shrinker can't see
        String keep = source("res/raw/keep.xml");
        for (String key : Carriers.KEYS) {
            assertTrue("Not kept: " + key, keep.contains("@string/" + key + ",") || keep.contains("@string/" + key + "\""));
        }
    }

    @Test
    public void everyChoosableCarrierHasALogo() {
        for (String key : Carriers.KEYS) {
            assertTrue("No logo for " + key, Carriers.logoResId(key) != 0);
        }
        assertEquals(0, Carriers.logoResId(null));
        assertEquals(0, Carriers.logoResId("unknown"));
    }

    @Test
    public void recentCarriersAreTheNewestOnesOnceEach() {
        List<String> tracked = Arrays.asList(null, "elta", "acsSkroutzLastMile", "elta", "unknown", "acs", "plaisioBoxNow", "dhl");
        assertEquals(Arrays.asList("elta", "acs", "plaisio"), Carriers.recent(tracked, 3));
        assertEquals(Collections.emptyList(), Carriers.recent(Collections.emptyList(), 3));
    }

    @Test
    public void recentCarriersMoveFirstWithoutLosingAny() {
        List<String> keys = Carriers.withRecentFirst(Arrays.asList("speedex", "elta"));
        assertEquals(Arrays.asList("speedex", "elta", "acs"), keys.subList(0, 3));
        assertEquals(Carriers.KEYS.length, keys.size());
        assertTrue(keys.containsAll(Arrays.asList(Carriers.KEYS)));
    }

    @Test
    public void combinedCarriersCountAsTheCarrierChosen() {
        assertEquals("acs", Carriers.chosenAs("acsSkroutzLastMile"));
        assertEquals("plaisio", Carriers.chosenAs("plaisioBoxNow"));
        assertEquals("plaisio", Carriers.chosenAs("plaisio"));
        assertEquals("geniki", Carriers.chosenAs("geniki"));
        assertNull(Carriers.chosenAs(null));
    }

    @Test
    public void onlyListedCarriersCanBeChosen() {
        assertTrue(Carriers.isChoosable("boxNow"));
        assertFalse(Carriers.isChoosable("acsSkroutzLastMile"));
        assertFalse(Carriers.isChoosable(""));
        assertFalse(Carriers.isChoosable(null));
    }
}
