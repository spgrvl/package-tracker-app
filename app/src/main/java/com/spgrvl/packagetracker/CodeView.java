package com.spgrvl.packagetracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.zxing.common.BitMatrix;

/** Draws a barcode or QR in whole pixels, so that its lines stay sharp for scanners. Always black on white. */
public class CodeView extends View {
    private final Paint paint = new Paint();
    private BitMatrix matrix;
    private int maxWidth;
    private int barcodeHeight;

    public CodeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        paint.setColor(Color.BLACK);
        setBackgroundResource(R.drawable.bg_code);
    }

    /** Shows a code up to the given width. QR codes are square, barcodes get the given height. */
    void show(BitMatrix matrix, int maxWidthDp, int barcodeHeightDp) {
        float density = getResources().getDisplayMetrics().density;
        this.matrix = matrix;
        this.maxWidth = Math.round(maxWidthDp * density);
        this.barcodeHeight = Math.round(barcodeHeightDp * density);
        requestLayout();
        invalidate();
    }

    private boolean isBarcode() {
        return matrix.getHeight() == 1;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = resolveSize(maxWidth, widthMeasureSpec);
        width = Math.min(width, maxWidth);
        setMeasuredDimension(width, matrix == null || !isBarcode() ? width : barcodeHeight);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (matrix == null) {
            return;
        }
        int columns = matrix.getWidth();
        float module = (float) getWidth() / columns;
        // Only the small preview of a long barcode can get below one pixel per module
        if (module >= 1) {
            module = (float) Math.floor(module);
        }
        float left = Math.round((getWidth() - columns * module) / 2);
        // The quiet zone above and below a barcode isn't part of the matrix
        float top = isBarcode() ? Math.round(getHeight() * 0.08f) : left;
        float rowHeight = isBarcode() ? getHeight() - 2 * top : module;
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < columns; x++) {
                int start = x;
                while (x < columns && matrix.get(x, y)) {
                    x++;
                }
                if (x > start) {
                    canvas.drawRect(left + start * module, top + y * rowHeight,
                            left + x * module, top + (y + 1) * rowHeight, paint);
                }
            }
        }
    }
}
