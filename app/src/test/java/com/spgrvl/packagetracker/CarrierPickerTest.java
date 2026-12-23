package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class CarrierPickerTest {
    private static final List<CarrierPicker.Entry> ENTRIES = entries();

    /** The real list, with the shipped names in both languages. */
    private static List<CarrierPicker.Entry> entries() {
        StringResources english = StringResources.load("values");
        StringResources greek = StringResources.load("values-el");
        List<CarrierPicker.Entry> entries = new ArrayList<>();
        entries.add(entry(null, "auto_detect", english, greek));
        for (String key : Carriers.KEYS) {
            entries.add(entry(key, key, english, greek));
        }
        return entries;
    }

    private static CarrierPicker.Entry entry(String key, String name, StringResources english, StringResources greek) {
        String englishName = english.stringsWithPrefix(name).get(name);
        return new CarrierPicker.Entry(key, englishName, greek.stringsWithPrefix(name).get(name), englishName);
    }

    /** The carriers listed for a text, after checking that Auto-detect comes first. */
    private static List<String> found(String text) {
        List<String> keys = new ArrayList<>();
        for (CarrierPicker.Entry entry : CarrierPicker.filter(ENTRIES, text)) {
            keys.add(entry.key);
        }
        assertNull(keys.remove(0));
        return keys;
    }

    @Test
    public void nothingTypedListsEverything() {
        assertEquals(Arrays.asList(Carriers.KEYS), found(null));
        assertEquals(Arrays.asList(Carriers.KEYS), found(""));
        assertEquals(Arrays.asList(Carriers.KEYS), found(" - "));
    }

    @Test
    public void accentsAndCaseAreIgnored() {
        for (String text : new String[]{"αιολος", "Αίολος", "ΑΙΟΛΟΣ", "αίολοσ"}) {
            assertEquals(text, Collections.singletonList("aiolos"), found(text));
        }
    }

    @Test
    public void namesAreFoundInBothLanguages() {
        assertEquals(Collections.singletonList("elta"), found("elta"));
        assertEquals(Collections.singletonList("elta"), found("ελτ"));
        assertEquals(Collections.singletonList("geniki"), found("γενική ταχ"));
        assertEquals(Collections.singletonList("geniki"), found("geniki"));
        assertEquals(Collections.singletonList("plaisio"), found("πλαισιο"));
    }

    @Test
    public void spacesAndPunctuationAreIgnored() {
        assertEquals(Collections.singletonList("boxNow"), found("box now"));
        assertEquals(Collections.singletonList("packMan"), found("packman"));
        assertEquals(Collections.singletonList("eshop"), found("eshop"));
        assertEquals(Collections.singletonList("easyMail"), found("easymail "));
    }

    @Test
    public void anyWordOfANameIsFoundByItsStart() {
        assertEquals(Collections.singletonList("courierCenter"), found("center"));
        assertEquals(Collections.singletonList("skroutzLastMile"), found("last"));
        assertEquals(Collections.singletonList("boxNow"), found("now"));
        assertEquals(Collections.emptyList(), found("routz"));
    }

    @Test
    public void unknownNamesLeaveOnlyAutoDetect() {
        assertEquals(Collections.emptyList(), found("zzz"));
        assertNull(CarrierPicker.onlyMatch(ENTRIES, "zzz"));
    }

    @Test
    public void onlyAnUnambiguousTextStandsForACarrier() {
        assertEquals("skroutzLastMile", CarrierPicker.onlyMatch(ENTRIES, "skr").key);
        assertEquals(ENTRIES.get(0), CarrierPicker.onlyMatch(ENTRIES, "αυτοματος"));
        assertNull(CarrierPicker.onlyMatch(ENTRIES, "courier"));
        assertNull(CarrierPicker.onlyMatch(ENTRIES, ""));
    }

    @Test
    public void everyCarrierIsFoundByItsOwnName() {
        for (CarrierPicker.Entry entry : ENTRIES) {
            assertEquals(entry, CarrierPicker.onlyMatch(ENTRIES, entry.label));
        }
    }
}
