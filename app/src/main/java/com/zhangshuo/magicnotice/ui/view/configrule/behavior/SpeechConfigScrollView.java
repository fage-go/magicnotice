package com.zhangshuo.magicnotice.ui.view.configrule.behavior;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ScrollView;

/** Keeps the existing sheet footer in view when several speech rows are added. */
public final class SpeechConfigScrollView extends ScrollView {
    public SpeechConfigScrollView(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onMeasure(int width, int height) {
        int limit = Math.round(getResources().getDisplayMetrics().heightPixels * .75f);
        if (MeasureSpec.getMode(height) != MeasureSpec.UNSPECIFIED) {
            limit = Math.min(limit, MeasureSpec.getSize(height));
        }
        super.onMeasure(width, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST));
    }
}
