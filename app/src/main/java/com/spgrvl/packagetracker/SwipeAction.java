package com.spgrvl.packagetracker;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.preference.PreferenceManager;

/** What swiping a package in the list does. The user chooses one per direction, for active and for completed packages. */
enum SwipeAction {
    COMPLETE("complete", R.string.swipe_complete, R.drawable.ic_check_circle, R.color.swipe_complete),
    ACTIVATE("activate", R.string.swipe_activate, R.drawable.ic_back, R.color.swipe_activate),
    PICKUP("pickup", R.string.show_for_pickup, R.drawable.ic_barcode, R.color.swipe_pickup),
    READ("read", R.string.swipe_read_unread, R.drawable.ic_eye, R.color.swipe_read),
    COPY("copy", R.string.swipe_copy, R.drawable.ic_copy, R.color.swipe_copy),
    EDIT("edit", R.string.edit, R.drawable.ic_edit, R.color.swipe_edit),
    DELETE("delete", R.string.delete, R.drawable.ic_delete, R.color.swipe_delete),
    NONE("none", R.string.swipe_none, 0, 0);

    /** Its value in the settings */
    final String value;
    @StringRes private final int labelRes;
    @DrawableRes final int iconRes;
    @ColorRes final int colorRes;

    SwipeAction(String value, int labelRes, int iconRes, int colorRes) {
        this.value = value;
        this.labelRes = labelRes;
        this.iconRes = iconRes;
        this.colorRes = colorRes;
    }

    String label(Context context, boolean unread) {
        if (this == READ) {
            return context.getString(unread ? R.string.swipe_mark_read : R.string.swipe_mark_unread);
        }
        return context.getString(labelRes);
    }

    /** The action the user chose for a swipe right or left on an active or completed package. */
    static SwipeAction forSwipe(Context context, boolean right, boolean completed) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return fromValue(preferences.getString(key(right, completed), null), right, completed);
    }

    static String key(boolean right, boolean completed) {
        return "pref_swipe_" + (completed ? "completed" : "active") + (right ? "_right" : "_left");
    }

    static SwipeAction fromValue(String value, boolean right, boolean completed) {
        for (SwipeAction action : values()) {
            // A package can't move to the tab it's already in
            if (action != (completed ? COMPLETE : ACTIVATE) && action.value.equals(value)) {
                return action;
            }
        }
        return defaultFor(right, completed);
    }

    /** Also the default values in preferences.xml. */
    static SwipeAction defaultFor(boolean right, boolean completed) {
        if (completed) {
            return right ? ACTIVATE : DELETE;
        }
        return right ? READ : COMPLETE;
    }
}
