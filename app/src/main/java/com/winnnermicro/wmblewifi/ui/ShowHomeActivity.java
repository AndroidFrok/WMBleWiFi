package com.winnnermicro.wmblewifi.ui;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.winnnermicro.wmblewifi.R;
import com.winnnermicro.wmblewifi.util.Utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;

public class ShowHomeActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setActionBar();
    }
    private void setActionBar() {
        ActionBar actionBar = getSupportActionBar();
        //以下代码用于去除阴影
        if (Build.VERSION.SDK_INT >= 21) {
            actionBar.setElevation(0);
        }
        // 显示标题
        actionBar.setDisplayShowTitleEnabled(false);
        actionBar.setDisplayHomeAsUpEnabled(false);
        actionBar.setDisplayShowHomeEnabled(false);
        actionBar.setIcon(R.drawable.back);
        //显示自定义视图
        actionBar.setDisplayShowCustomEnabled(true);
        ImageButton imageButton = new ImageButton(this);
        imageButton.setBackgroundResource(R.drawable.back_img);
        imageButton.setLayoutParams(new LinearLayout.LayoutParams(Utils.dpToPx(22,this), Utils.dpToPx(22, this)));
        imageButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
        LinearLayout actionbarLayout = new LinearLayout(this);
        actionbarLayout.addView(imageButton);
        ActionBar.LayoutParams mP = new ActionBar.LayoutParams(ActionBar.LayoutParams.MATCH_PARENT,
                ActionBar.LayoutParams.WRAP_CONTENT);
        int leftMargin = Utils.dpToPx(10, this);
        mP.setMargins(leftMargin,0,leftMargin,0);
        actionBar.setCustomView(actionbarLayout,mP);
    }
    /*@Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        Toast.makeText(this, "OptionsItemSelected " + item.getItemId(), Toast.LENGTH_SHORT).show();
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }*/
}
