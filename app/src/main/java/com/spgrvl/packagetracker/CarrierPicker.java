package com.spgrvl.packagetracker;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The carrier field of the add and edit dialogs: a dropdown of the carriers that narrows down while typing.
 * Keeps the chosen carrier itself rather than its position, which changes as the list is filtered.
 */
final class CarrierPicker {
    /** An entry of the list: a carrier, or Auto-detect with a null key. */
    static final class Entry {
        final String key;
        final String label;
        private final List<String> searchable = new ArrayList<>();

        /** @param names what the entry can be found by, e.g. its name in each language */
        Entry(String key, String label, String... names) {
            this.key = key;
            this.label = label;
            for (String name : names) {
                addWordStarts(name, searchable);
            }
        }

        boolean matches(String query) {
            for (String text : searchable) {
                if (text.startsWith(query)) {
                    return true;
                }
            }
            return false;
        }
    }

    private final TextInputLayout field;
    private final MaterialAutoCompleteTextView dropdown;
    private final List<Entry> entries;
    private final PickerAdapter adapter;
    private Entry chosen;
    private final int[] fieldLocation = new int[2];
    private int fieldTop;
    private int visibleBottom;

    /**
     * @param chosenKey the carrier to show as chosen, null for Auto-detect
     * @param recent    the carriers to list first
     */
    CarrierPicker(TextInputLayout field, String chosenKey, List<String> recent) {
        this.field = field;
        dropdown = (MaterialAutoCompleteTextView) Objects.requireNonNull(field.getEditText());
        entries = entries(field.getContext(), recent);
        adapter = new PickerAdapter(entries, recent.size());
        dropdown.setAdapter(adapter);
        // So that typing replaces the name shown
        dropdown.setSelectAllOnFocus(true);
        dropdown.setOnClickListener(view -> dropdown.post(() -> {
            // Also when the field was focused already, e.g. from opening the list with the arrow
            if (dropdown.getText().toString().equals(chosen.label)) {
                dropdown.selectAll();
            }
        }));

        chosen = entries.get(0);
        for (Entry entry : entries) {
            if (Objects.equals(entry.key, chosenKey)) {
                chosen = entry;
            }
        }
        showChosen();

        dropdown.setOnItemClickListener((parent, view, position, id) -> {
            choose(adapter.getItem(position));
            leaveField();
        });
        dropdown.setOnEditorActionListener((view, actionId, event) -> {
            if (confirm()) {
                leaveField();
            }
            return true;
        });
        dropdown.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (field.getError() != null) {
                    field.setError(null);
                }
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        // The field's own listener updates the dropdown arrow
        View.OnFocusChangeListener fieldListener = dropdown.getOnFocusChangeListener();
        dropdown.setOnFocusChangeListener((view, hasFocus) -> {
            if (fieldListener != null) {
                fieldListener.onFocusChange(view, hasFocus);
            }
            if (!hasFocus) {
                Entry typed = typedEntry();
                choose(typed != null ? typed : chosen);
            }
        });
        dropdown.getViewTreeObserver().addOnGlobalLayoutListener(this::fitListToKeyboard);
    }

    /** Places the open list again when the keyboard opens or closes: it's sized before that, and would go off the screen. */
    private void fitListToKeyboard() {
        Rect visible = new Rect();
        dropdown.getWindowVisibleDisplayFrame(visible);
        dropdown.getLocationOnScreen(fieldLocation);
        if (visible.bottom == visibleBottom && fieldLocation[1] == fieldTop) {
            return;
        }
        visibleBottom = visible.bottom;
        fieldTop = fieldLocation[1];
        if (dropdown.isPopupShowing()) {
            dropdown.showDropDown();
        }
    }

    /** The chosen carrier's key, null for Auto-detect. */
    String chosenKey() {
        return chosen.key;
    }

    /**
     * Settles text that was typed without picking an entry: takes the only entry it matches, or else
     * asks for one and returns false, so that a carrier typed halfway isn't silently ignored.
     */
    boolean confirm() {
        Entry typed = typedEntry();
        if (typed == null) {
            field.setError(field.getContext().getString(R.string.pick_carrier_from_list));
            return false;
        }
        choose(typed);
        return true;
    }

    /** The entry the field's text stands for, or null if it's not clear. */
    private Entry typedEntry() {
        String text = dropdown.getText().toString();
        return text.equals(chosen.label) ? chosen : onlyMatch(entries, text);
    }

    private void choose(Entry entry) {
        chosen = entry;
        showChosen();
    }

    private void showChosen() {
        field.setError(null);
        // Without filtering by the name shown, so that the whole list is there the next time it opens
        dropdown.setText(chosen.label, false);
        adapter.getFilter().filter(null);
        showIcon();
    }

    /** Closes the keyboard and leaves the field, so that the next tap selects the name again. */
    private void leaveField() {
        InputMethodManager keyboard = ContextCompat.getSystemService(field.getContext(), InputMethodManager.class);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(dropdown.getWindowToken(), 0);
        }
        dropdown.clearFocus();
    }

    /** The chosen carrier's logo before the field, or the generic truck icon for Auto-detect. */
    private void showIcon() {
        if (chosen.key == null) {
            field.setStartIconDrawable(R.drawable.ic_local_shipping);
            field.setStartIconTintList(ContextCompat.getColorStateList(field.getContext(), R.color.text_secondary));
        } else {
            field.setStartIconDrawable(fieldLogo(field.getContext(), Carriers.logoResId(chosen.key)));
            // Logos keep their own colours
            field.setStartIconTintList(null);
        }
    }

    /** A logo scaled to fit the field's icon space (as wide as the list's, at most), keeping its proportions. */
    private static Drawable fieldLogo(Context context, int resId) {
        Drawable logo = ContextCompat.getDrawable(context, resId);
        float density = context.getResources().getDisplayMetrics().density;
        float maxWidth = 40 * density, maxHeight = 24 * density;
        float scale = Math.min(maxWidth / logo.getIntrinsicWidth(), maxHeight / logo.getIntrinsicHeight());
        LayerDrawable fitted = new LayerDrawable(new Drawable[]{logo});
        fitted.setLayerSize(0, Math.round(logo.getIntrinsicWidth() * scale), Math.round(logo.getIntrinsicHeight() * scale));
        return fitted;
    }

    /** Auto-detect, then the recent carriers, then the rest, all found by their Greek and English names. */
    private static List<Entry> entries(Context context, List<String> recent) {
        Context greek = inLanguage(context, "el");
        Context english = inLanguage(context, "en");
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry(null, context.getString(R.string.auto_detect),
                greek.getString(R.string.auto_detect), english.getString(R.string.auto_detect)));
        for (String key : Carriers.withRecentFirst(recent)) {
            entries.add(new Entry(key, Carriers.displayName(context, key),
                    Carriers.displayName(greek, key), Carriers.displayName(english, key)));
        }
        return entries;
    }

    private static Context inLanguage(Context context, String language) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(language));
        return context.createConfigurationContext(config);
    }

    /** The entries to list for a typed text: Auto-detect (the first one) always, the rest if they match. */
    static List<Entry> filter(List<Entry> entries, CharSequence text) {
        String query = normalized(text);
        List<Entry> shown = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.key == null || entry.matches(query)) {
                shown.add(entry);
            }
        }
        return shown;
    }

    /** The entry a typed text matches when there is exactly one, else null. */
    static Entry onlyMatch(List<Entry> entries, CharSequence text) {
        String query = normalized(text);
        Entry match = null;
        for (Entry entry : entries) {
            if (entry.matches(query)) {
                if (match != null) {
                    return null;
                }
                match = entry;
            }
        }
        return match;
    }

    /** Adds the name from each of its words on, so that "center" finds "Courier Center" and "now" finds "BoxNow". */
    private static void addWordStarts(String name, List<String> into) {
        for (int i = 0; i < name.length(); i++) {
            char previous = i > 0 ? name.charAt(i - 1) : ' ';
            char current = name.charAt(i);
            boolean camelCase = Character.isLowerCase(previous) && Character.isUpperCase(current);
            if (Character.isLetterOrDigit(current) && (!Character.isLetterOrDigit(previous) || camelCase)) {
                into.add(normalized(name.substring(i)));
            }
        }
    }

    /**
     * Text without accents, letter case, spaces and punctuation: "Pack-Man" and "packman" are the same.
     * Without regular expressions, which are slow enough here to delay the dialog.
     */
    static String normalized(CharSequence text) {
        if (text == null) {
            return "";
        }
        // Accents become characters of their own, which aren't letters
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        StringBuilder normalized = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = Character.toLowerCase(decomposed.charAt(i));
            if (Character.isLetterOrDigit(c)) {
                normalized.append(c == 'ς' ? 'σ' : c);
            }
        }
        return normalized.toString();
    }

    /** Entries with each carrier's logo before its name, and a search icon for Auto-detect. */
    private static final class PickerAdapter extends BaseAdapter implements Filterable {
        private final List<Entry> all;
        private final int recentCount;
        private List<Entry> shown;

        PickerAdapter(List<Entry> all, int recentCount) {
            this.all = all;
            this.recentCount = recentCount;
            shown = all;
        }

        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Entry getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView != null ? convertView
                    : LayoutInflater.from(parent.getContext()).inflate(R.layout.carrier_picker_item, parent, false);
            Entry entry = getItem(position);
            ((TextView) view.findViewById(R.id.carrier_name)).setText(entry.label);
            ((ImageView) view.findViewById(R.id.carrier_logo)).setImageResource(
                    entry.key != null ? Carriers.logoResId(entry.key) : R.drawable.ic_search);
            // Sets the recent carriers apart from the rest, as long as the list isn't filtered
            boolean lastRecent = recentCount > 0 && position == recentCount && shown.size() == all.size();
            view.findViewById(R.id.recent_divider).setVisibility(lastRecent ? View.VISIBLE : View.GONE);
            return view;
        }

        private final Filter filter = new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence text) {
                FilterResults results = new FilterResults();
                List<Entry> matching = CarrierPicker.filter(all, text);
                results.values = matching;
                results.count = matching.size();
                return results;
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void publishResults(CharSequence text, FilterResults results) {
                shown = (List<Entry>) results.values;
                notifyDataSetChanged();
            }

            @Override
            public CharSequence convertResultToString(Object result) {
                return ((Entry) result).label;
            }
        };

        @Override
        public Filter getFilter() {
            return filter;
        }
    }
}
