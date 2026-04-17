package com.winnnermicro.wmblewifi.ui.preference;


import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import com.winnnermicro.wmblewifi.R;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceViewHolder;

public class MyPreferenceCategory extends PreferenceCategory {
    public MyPreferenceCategory(Context context) {
        super(context);
    }

    public MyPreferenceCategory(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public MyPreferenceCategory(Context context, AttributeSet attrs,
                                int defStyle) {
        super(context, attrs, defStyle);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        TextView titleView = (TextView) holder.findViewById(android.R.id.title);
        titleView.setTextSize(2, 14);
        titleView.setTextColor(this.getContext().getResources().getColor(R.color.preferenceCategoryText));
    }
}
