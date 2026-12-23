package com.spgrvl.packagetracker;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.CursorIndexOutOfBoundsException;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.zxing.common.BitMatrix;

import java.util.List;

/** Shows a package's number in large digits with a barcode and a QR, for the clerk at a pickup counter. */
public class PickupActivity extends AppCompatActivity {
    private static final String EXTRA_TRACKING = "tracking";
    private static final String STATE_QR = "qr";

    private static final int CODE_MAX_WIDTH_DP = 420;
    // About 0.19 mm, the thinnest line common handheld scanners are rated for
    private static final float MIN_BARCODE_MODULE_DP = 1.2f;

    private String tracking;
    private BitMatrix barcode;
    private BitMatrix qr;
    private boolean showingQr;

    static Intent intent(Context context, String tracking) {
        return new Intent(context, PickupActivity.class).putExtra(EXTRA_TRACKING, tracking);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Enable edge-to-edge display
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_pickup);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            androidx.core.graphics.Insets systemBarsInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBarsInsets.left, 0, systemBarsInsets.right, systemBarsInsets.bottom);
            // Toolbar extends behind the status bar, like on the details screen
            toolbar.setPadding(toolbar.getPaddingLeft(), systemBarsInsets.top, toolbar.getPaddingRight(), 0);
            return insets;
        });

        // Scanners need a bright screen that stays on. Both only last while this screen is shown
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        getWindow().setAttributes(window);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tracking = getIntent().getStringExtra(EXTRA_TRACKING);
        List<String> indexEntry;
        try {
            indexEntry = new DatabaseHelper(this).getIndexEntry(tracking);
        } catch (CursorIndexOutOfBoundsException e) {
            // Deleted since
            finish();
            return;
        }
        String customName = indexEntry.get(4);
        String carrier = Carriers.displayName(this, indexEntry.get(6));
        toolbar.setTitle(customName != null ? customName : carrier);
        toolbar.setSubtitle(customName != null ? carrier : null);

        TextView number = findViewById(R.id.pickupNumber);
        number.setText(PickupCodes.readable(tracking));
        findViewById(R.id.pickupCopy).setOnClickListener(v -> copyTracking());

        barcode = PickupCodes.barcode(tracking);
        qr = PickupCodes.qr(tracking);
        showingQr = savedInstanceState != null ? savedInstanceState.getBoolean(STATE_QR) : !barcodeIsReadable();
        findViewById(R.id.pickupSwap).setOnClickListener(v -> {
            showingQr = !showingQr;
            showCodes();
        });
        showCodes();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_QR, showingQr);
    }

    /** Whether the barcode's lines are thick enough to scan on this screen; long numbers make them thinner. */
    private boolean barcodeIsReadable() {
        // 16dp margins on each side
        int availableDp = Math.min(CODE_MAX_WIDTH_DP, getResources().getConfiguration().screenWidthDp - 32);
        return barcode != null && barcode.getWidth() * MIN_BARCODE_MODULE_DP <= availableDp;
    }

    /** The chosen code large, and the other one as a small preview on the button that swaps them. */
    private void showCodes() {
        CodeView large = findViewById(R.id.pickupCode);
        CodeView small = findViewById(R.id.pickupOtherCode);
        TextView swapText = findViewById(R.id.pickupSwapText);
        BitMatrix shown = showingQr ? qr : barcode;
        BitMatrix other = showingQr ? barcode : qr;

        large.setVisibility(shown != null ? View.VISIBLE : View.GONE);
        if (shown != null) {
            large.show(shown, showingQr ? 296 : CODE_MAX_WIDTH_DP, 210);
            large.setContentDescription(getString(showingQr ? R.string.qr_of : R.string.barcode_of, tracking));
        }
        findViewById(R.id.pickupSwap).setVisibility(other != null ? View.VISIBLE : View.GONE);
        if (other != null) {
            small.show(other, showingQr ? 120 : 76, 76);
            swapText.setText(showingQr ? R.string.show_barcode : R.string.show_qr);
        }
    }

    private void copyTracking() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("text", tracking));
        Toast.makeText(this, R.string.tracking_copied_clipboard, Toast.LENGTH_LONG).show();
    }
}
