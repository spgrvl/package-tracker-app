package com.spgrvl.packagetracker;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

/** Swipes on the packages of a list, showing the action behind the card as it moves. */
class SwipeCallback extends ItemTouchHelper.SimpleCallback {
    // Part of the list's width to swipe for the action to run
    private static final float THRESHOLD = 0.35f;
    // The default lets a quick diagonal scroll run an action
    private static final float ESCAPE_VELOCITY_FACTOR = 5f;

    private final MainActivity activity;
    private final boolean completed;
    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private boolean swiping;

    SwipeCallback(MainActivity activity, boolean completed) {
        super(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT);
        this.activity = activity;
        this.completed = completed;
        text.setColor(ContextCompat.getColor(activity, R.color.white));
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14, activity.getResources().getDisplayMetrics()));
    }

    void attachTo(RecyclerView list) {
        new ItemTouchHelper(this).attachToRecyclerView(list);
        // Must come after the swipes, to get only what they leave
        list.addOnItemTouchListener(new SidewaysTapBlocker(ViewConfiguration.get(activity).getScaledTouchSlop()));
    }

    /** Whether a card is being swiped or still moving, so the list must not be redrawn. */
    boolean isSwiping() {
        return swiping;
    }

    @Override
    public boolean isLongPressDragEnabled() {
        return false;
    }

    @Override
    public boolean onMove(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder holder, @NonNull RecyclerView.ViewHolder target) {
        return false;
    }

    @Override
    public int getSwipeDirs(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder holder) {
        if (activity.isInSelectionMode) {
            return 0;
        }
        return (action(true) != SwipeAction.NONE ? ItemTouchHelper.RIGHT : 0)
                | (action(false) != SwipeAction.NONE ? ItemTouchHelper.LEFT : 0);
    }

    private SwipeAction action(boolean right) {
        return SwipeAction.forSwipe(activity, right, completed);
    }

    @Override
    public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder holder) {
        return THRESHOLD;
    }

    @Override
    public float getSwipeEscapeVelocity(float defaultValue) {
        return defaultValue * ESCAPE_VELOCITY_FACTOR;
    }

    @Override
    public void onSelectedChanged(@Nullable RecyclerView.ViewHolder holder, int actionState) {
        super.onSelectedChanged(holder, actionState);
        if (holder != null && actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
            swiping = true;
            CustomIndexRvAdapter.ViewHolder card = (CustomIndexRvAdapter.ViewHolder) holder;
            card.swipedTracking = card.shownTracking;
            card.swipePastThreshold = false;
        }
    }

    @Override
    public void clearView(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder holder) {
        super.clearView(list, holder);
        swiping = false;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
        CustomIndexRvAdapter.ViewHolder card = (CustomIndexRvAdapter.ViewHolder) holder;
        // Never act on another package, if the list changed while the card was moving
        if (card.shownTracking == null || !card.shownTracking.equals(card.swipedTracking)) {
            RecyclerView.Adapter<?> adapter = holder.getBindingAdapter();
            if (adapter != null) {
                adapter.notifyItemChanged(holder.getBindingAdapterPosition());
            }
            return;
        }
        activity.runSwipeAction(action(direction == ItemTouchHelper.RIGHT), card.shownTracking);
    }

    @Override
    public void onChildDraw(@NonNull Canvas canvas, @NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder holder,
                            float dX, float dY, int actionState, boolean isCurrentlyActive) {
        SwipeAction action = dX == 0 ? SwipeAction.NONE : action(dX > 0);
        if (action != SwipeAction.NONE) {
            drawAction(canvas, (CustomIndexRvAdapter.ViewHolder) holder, action, dX > 0);
            if (isCurrentlyActive) {
                vibratePastThreshold((CustomIndexRvAdapter.ViewHolder) holder, Math.abs(dX) > list.getWidth() * THRESHOLD);
            }
        }
        super.onChildDraw(canvas, list, holder, dX, dY, actionState, isCurrentlyActive);
    }

    private void drawAction(Canvas canvas, CustomIndexRvAdapter.ViewHolder holder, SwipeAction action, boolean right) {
        View card = holder.itemView;
        background.setColor(ContextCompat.getColor(activity, action.colorRes));
        canvas.drawRoundRect(card.getLeft(), card.getTop(), card.getRight(), card.getBottom(), dp(12), dp(12), background);

        float centerY = (card.getTop() + card.getBottom()) / 2f;
        int size = dp(24);
        int iconLeft = right ? card.getLeft() + dp(20) : card.getRight() - dp(20) - size;
        Drawable icon = ContextCompat.getDrawable(activity, action.iconRes);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(ContextCompat.getColor(activity, R.color.white));
            int top = Math.round(centerY - size / 2f);
            icon.setBounds(iconLeft, top, iconLeft + size, top + size);
            icon.draw(canvas);
        }

        text.setTextAlign(right ? Paint.Align.LEFT : Paint.Align.RIGHT);
        canvas.drawText(action.label(activity, holder.unread), right ? iconLeft + size + dp(12) : iconLeft - dp(12),
                centerY - (text.ascent() + text.descent()) / 2, text);
    }

    /** A light tick when letting go would run the action. */
    private void vibratePastThreshold(CustomIndexRvAdapter.ViewHolder holder, boolean past) {
        if (past && !holder.swipePastThreshold) {
            holder.itemView.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
        }
        holder.swipePastThreshold = past;
    }

    private int dp(int dp) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, activity.getResources().getDisplayMetrics()));
    }

    /** Keeps a sideways move with no action from counting as a tap, which would open the package. */
    private static class SidewaysTapBlocker extends RecyclerView.SimpleOnItemTouchListener {
        private final int touchSlop;
        private float downX;
        private float downY;

        SidewaysTapBlocker(int touchSlop) {
            this.touchSlop = touchSlop;
        }

        @Override
        public boolean onInterceptTouchEvent(@NonNull RecyclerView list, @NonNull MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                return false;
            }
            float movedX = Math.abs(event.getX() - downX);
            // Also as the finger lifts, because a busy phone may report no moves before that
            return list.getScrollState() == RecyclerView.SCROLL_STATE_IDLE
                    && movedX > touchSlop && movedX > Math.abs(event.getY() - downY);
        }
    }
}
