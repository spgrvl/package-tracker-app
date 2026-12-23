package com.spgrvl.packagetracker;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The carriers a user can choose for a package instead of having it auto-detected. */
final class Carriers {
    // Keys as used by UpdateTrackingDetails.getWebsite(), named after their string resources.
    // Combined carriers (e.g. acsSkroutzLastMile, plaisioBoxNow) are results of tracking, not choices.
    static final String[] KEYS = {
            "acs", "aiolos", "bizCourier", "boxNow", "cleverPoint", "cometHellas", "courierCenter", "delatolas",
            "dhl", "diakinisis", "easyMail", "elta", "eshop", "geniki", "ikea", "packMan", "plaisio", "skroutzLastMile", "speedex"};

    private Carriers() {
    }

    static boolean isChoosable(String key) {
        if (key == null) {
            return false;
        }
        for (String k : KEYS) {
            if (k.equals(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The carrier a tracked carrier was chosen as: combined carriers come from tracking ACS
     * (handed to Skroutz Last Mile) or a Plaisio order (handed to a courier).
     */
    static String chosenAs(String carrier) {
        if (carrier == null) {
            return null;
        }
        if (carrier.equals("acsSkroutzLastMile")) {
            return "acs";
        }
        if (carrier.startsWith("plaisio")) {
            return "plaisio";
        }
        return carrier;
    }

    /**
     * The carriers last used, newest first and each once.
     *
     * @param tracked the carriers of the packages, newest first, with nulls for unknown ones
     */
    static List<String> recent(List<String> tracked, int limit) {
        List<String> recent = new ArrayList<>();
        for (String carrier : tracked) {
            String key = chosenAs(carrier);
            if (recent.size() < limit && isChoosable(key) && !recent.contains(key)) {
                recent.add(key);
            }
        }
        return recent;
    }

    /** All the carriers, the recent ones first and the rest in KEYS order. */
    static List<String> withRecentFirst(List<String> recent) {
        Set<String> keys = new LinkedHashSet<>(recent);
        keys.addAll(Arrays.asList(KEYS));
        return new ArrayList<>(keys);
    }

    /** The name of a tracked carrier, combined ones included, or "Unknown carrier" for null. */
    static String displayName(Context context, String carrier) {
        int resId = carrier == null ? 0 : context.getResources().getIdentifier(carrier, "string", context.getPackageName());
        return context.getString(resId != 0 ? resId : R.string.unknown_carrier);
    }

    /** The logo of a tracked carrier, combined ones included, or 0 when there is none. */
    static int logoResId(String carrier) {
        if (carrier == null) return 0;
        switch (carrier) {
            case "acs":             return R.drawable.ic_carrier_acs;
            case "acsSkroutzLastMile": return R.drawable.ic_carrier_acs_skroutz_last_mile;
            case "aiolos":          return R.drawable.ic_carrier_aiolos;
            case "bizCourier":      return R.drawable.ic_carrier_biz_courier;
            case "boxNow":          return R.drawable.ic_carrier_boxnow;
            case "cleverPoint":     return R.drawable.ic_carrier_clever_point;
            case "cometHellas":     return R.drawable.ic_carrier_comet_hellas;
            case "courierCenter":   return R.drawable.ic_carrier_courier_center;
            case "delatolas":       return R.drawable.ic_carrier_delatolas;
            case "dhl":             return R.drawable.ic_carrier_dhl;
            case "diakinisis":      return R.drawable.ic_carrier_diakinisis;
            case "easyMail":        return R.drawable.ic_carrier_easy_mail;
            case "elta":            return R.drawable.ic_carrier_elta;
            case "eshop":           return R.drawable.ic_carrier_eshop;
            case "plaisio":         return R.drawable.ic_carrier_plaisio;
            case "plaisioAiolos":   return R.drawable.ic_carrier_plaisio_aiolos;
            case "plaisioBoxNow":   return R.drawable.ic_carrier_plaisio_boxnow;
            case "plaisioDiakinisis": return R.drawable.ic_carrier_plaisio_diakinisis;
            case "plaisioEasyMail": return R.drawable.ic_carrier_plaisio_easy_mail;
            case "plaisioElta":     return R.drawable.ic_carrier_plaisio_elta;
            case "plaisioGeniki":   return R.drawable.ic_carrier_plaisio_geniki;
            case "plaisioSpeedex":  return R.drawable.ic_carrier_plaisio_speedex;
            case "geniki":          return R.drawable.ic_carrier_geniki;
            case "ikea":            return R.drawable.ic_carrier_ikea;
            case "packMan":         return R.drawable.ic_carrier_pack_man;
            case "skroutzLastMile": return R.drawable.ic_carrier_skroutz_last_mile;
            case "speedex":         return R.drawable.ic_carrier_speedex;
            default:                return 0;
        }
    }
}
