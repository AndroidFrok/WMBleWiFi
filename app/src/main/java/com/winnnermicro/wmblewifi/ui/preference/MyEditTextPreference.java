package com.winnnermicro.wmblewifi.ui.preference;

import android.content.Context;
import android.util.AttributeSet;

import com.winnnermicro.wmblewifi.R;

import androidx.preference.EditTextPreference;
import androidx.preference.PreferenceViewHolder;

public class MyEditTextPreference extends EditTextPreference {
    public MyEditTextPreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public MyEditTextPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public MyEditTextPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public MyEditTextPreference(Context context) {
        super(context);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.itemView.setBackgroundColor(this.getContext().getResources().getColor(R.color.tableItemBack));
    }
}
