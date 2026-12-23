package com.spgrvl.packagetracker;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The barcode, QR and easy-to-read form of a tracking number, for showing it at a pickup counter. */
final class PickupCodes {
    // Blank space scanners need around a code, in modules (the width of its thinnest line)
    private static final int BARCODE_QUIET_ZONE = 10;
    private static final int QR_QUIET_ZONE = 4;

    // e.g. SE123456789GR, 1234567890: digits, possibly with a few letters around them
    private static final Pattern MOSTLY_DIGITS = Pattern.compile("([A-Za-z]{0,4})([0-9]+)([A-Za-z]{0,4})");
    private static final Pattern LETTERS_AND_DIGITS = Pattern.compile("[A-Za-z0-9]+");

    private PickupCodes() {
    }

    /** A Code 128 barcode, one row high with one pixel per module, or null if it can't hold the text. */
    static BitMatrix barcode(String text) {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN, 2 * BARCODE_QUIET_ZONE);
        try {
            return new Code128Writer().encode(text, BarcodeFormat.CODE_128, 0, 1, hints);
        } catch (IllegalArgumentException e) {
            // Empty, or characters Code 128 doesn't have (e.g. Greek)
            return null;
        }
    }

    /** A QR code with one pixel per module, or null if it can't hold the text. */
    static BitMatrix qr(String text) {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN, QR_QUIET_ZONE);
        if (!text.matches("\\p{ASCII}*")) {
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        }
        try {
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints);
        } catch (WriterException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Splits a number with spaces so it can be read out, e.g. "SE 123 456 789 GR", "1234 5678 90". */
    static String readable(String number) {
        Matcher mostlyDigits = MOSTLY_DIGITS.matcher(number);
        if (mostlyDigits.matches()) {
            return (mostlyDigits.group(1) + " " + grouped(mostlyDigits.group(2)) + " " + mostlyDigits.group(3)).trim();
        }
        // Numbers with separators of their own (e.g. A-20799123) stay as printed on the label
        return LETTERS_AND_DIGITS.matcher(number).matches() ? grouped(number) : number;
    }

    /** Groups of four, or of three where they fit exactly, never leaving a single character alone. */
    private static String grouped(String text) {
        int length = text.length();
        if (length <= 5) {
            return text;
        }
        int size = length % 3 == 0 && length <= 9 ? 3 : 4;
        StringBuilder result = new StringBuilder();
        int start = 0;
        while (start < length) {
            int left = length - start;
            int take = Math.min(left == size + 1 ? size - 1 : size, left);
            if (start > 0) {
                result.append(' ');
            }
            result.append(text, start, start + take);
            start += take;
        }
        return result.toString();
    }
}
