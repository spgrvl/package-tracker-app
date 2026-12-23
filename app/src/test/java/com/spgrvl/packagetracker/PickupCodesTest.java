package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;

import org.junit.Test;

public class PickupCodesTest {
    // Made-up numbers in the formats of different carriers and stores
    private static final String[] NUMBERS = {
            "SE000000000GR", "1234567890", "123456789012", "0123456789AB", "A-00000000", "SWS00000000",
            "00000000001234567890", "abc-123_x/9", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"};

    /** Reads a code back like a scanner would, from an image with several pixels per module. */
    private static Result scan(BitMatrix code) throws Exception {
        int scale = 4;
        int rows = code.getHeight() == 1 ? 60 : code.getHeight();
        int width = code.getWidth() * scale;
        int height = rows * scale;
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean black = code.get(x / scale, code.getHeight() == 1 ? 0 : y / scale);
                pixels[y * width + x] = black ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        return new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(width, height, pixels))));
    }

    @Test
    public void barcodesScanBackToTheExactNumber() throws Exception {
        for (String number : NUMBERS) {
            Result result = scan(PickupCodes.barcode(number));
            assertEquals(BarcodeFormat.CODE_128, result.getBarcodeFormat());
            assertEquals(number, result.getText());
        }
    }

    @Test
    public void qrCodesScanBackToTheExactNumber() throws Exception {
        for (String number : NUMBERS) {
            Result result = scan(PickupCodes.qr(number));
            assertEquals(BarcodeFormat.QR_CODE, result.getBarcodeFormat());
            assertEquals(number, result.getText());
        }
        assertEquals("ΔΕΜΑ1", scan(PickupCodes.qr("ΔΕΜΑ1")).getText());
    }

    @Test
    public void codesHaveBlankSpaceAround() {
        BitMatrix barcode = PickupCodes.barcode("SE000000000GR");
        BitMatrix qr = PickupCodes.qr("SE000000000GR");
        assertEquals(10, barcode.getEnclosingRectangle()[0]);
        assertEquals(20, barcode.getWidth() - barcode.getEnclosingRectangle()[2]);
        assertEquals(4, qr.getEnclosingRectangle()[0]);
        assertEquals(qr.getWidth(), qr.getHeight());
    }

    @Test
    public void numbersABarcodeCannotHoldStillGetAQr() {
        assertNull(PickupCodes.barcode("ΔΕΜΑ1"));
        assertNotNull(PickupCodes.qr("ΔΕΜΑ1"));
    }

    @Test
    public void readableNumbersAreGrouped() {
        assertEquals("SE 000 000 000 GR", PickupCodes.readable("SE000000000GR"));
        assertEquals("1234 5678 90", PickupCodes.readable("1234567890"));
        assertEquals("1234 5678 9012", PickupCodes.readable("123456789012"));
        assertEquals("0123 4567 89 AB", PickupCodes.readable("0123456789AB"));
        assertEquals("0F1E 2D3C 4B5A", PickupCodes.readable("0F1E2D3C4B5A"));
        assertEquals("12345", PickupCodes.readable("12345"));
        // No single character left alone at the end
        assertEquals("1234 5678 901 23", PickupCodes.readable("1234567890123"));
    }

    @Test
    public void numbersWithTheirOwnSeparatorsAreKept() {
        assertEquals("A-00000000", PickupCodes.readable("A-00000000"));
        assertEquals("ΔΕΜΑ1", PickupCodes.readable("ΔΕΜΑ1"));
    }

    @Test
    public void groupingOnlyAddsSpaces() {
        for (String number : NUMBERS) {
            assertEquals(number, PickupCodes.readable(number).replace(" ", ""));
            assertTrue(number, !PickupCodes.readable(number).contains("  "));
        }
    }
}
