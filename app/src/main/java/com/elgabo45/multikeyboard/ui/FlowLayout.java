package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Minimal wrapping layout for chips and color swatches. */
public class FlowLayout extends ViewGroup {

    private int horizontalGap;
    private int verticalGap;

    public FlowLayout(Context context) {
        super(context);
    }

    public void setSpacing(int horizontalGap, int verticalGap) {
        this.horizontalGap = horizontalGap;
        this.verticalGap = verticalGap;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int maxWidth =
                widthMode == MeasureSpec.UNSPECIFIED
                        ? Integer.MAX_VALUE
                        : Math.max(0, widthSize - getPaddingLeft() - getPaddingRight());

        int x = 0;
        int y = 0;
        int rowHeight = 0;
        int maxRowWidth = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            int childWidthSpec =
                    lp != null && lp.width > 0
                            ? MeasureSpec.makeMeasureSpec(lp.width, MeasureSpec.EXACTLY)
                            : MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.AT_MOST);
            int childHeightSpec =
                    lp != null && lp.height > 0
                            ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY)
                            : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            child.measure(childWidthSpec, childHeightSpec);
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            if (x > 0 && x + horizontalGap + cw > maxWidth) {
                x = 0;
                y += rowHeight + verticalGap;
                rowHeight = 0;
            }
            if (x > 0) {
                x += horizontalGap;
            }
            x += cw;
            if (ch > rowHeight) {
                rowHeight = ch;
            }
            if (x > maxRowWidth) {
                maxRowWidth = x;
            }
        }
        int contentHeight = y + rowHeight;
        int measuredWidth =
                resolveSize(maxRowWidth + getPaddingLeft() + getPaddingRight(), widthMeasureSpec);
        int measuredHeight =
                resolveSize(
                        contentHeight + getPaddingTop() + getPaddingBottom(), heightMeasureSpec);
        setMeasuredDimension(measuredWidth, measuredHeight);
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(android.util.AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams p) {
        return new LayoutParams(p);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int available = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
        int x = 0;
        int y = 0;
        int rowHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            if (x > 0 && x + horizontalGap + cw > available) {
                x = 0;
                y += rowHeight + verticalGap;
                rowHeight = 0;
            }
            if (x > 0) {
                x += horizontalGap;
            }
            int left = getPaddingLeft() + x;
            int top = getPaddingTop() + y;
            child.layout(left, top, left + cw, top + ch);
            x += cw;
            if (ch > rowHeight) {
                rowHeight = ch;
            }
        }
    }
}
