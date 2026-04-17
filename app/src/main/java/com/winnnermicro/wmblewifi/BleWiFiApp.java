package com.winnnermicro.wmblewifi;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import com.winnnermicro.wmblewifi.constants.BleWiFiConstants;

//import java.util.HashSet;
//import java.util.Set;

public class BleWiFiApp extends Application {

    private SharedPreferences mSettingsShared;

    @Override
    public void onCreate() {
        super.onCreate();
        mSettingsShared = getSharedPreferences(BleWiFiConstants.APP_SETTINGS_NAME, Context.MODE_PRIVATE);
    }


    public void putSettingString(String key, String value) {
        SharedPreferences.Editor editor = mSettingsShared.edit();
        editor.putString(key, value);
        editor.apply();
    }

    public String getSettingString(String key, String defaultValue) {
        return mSettingsShared.getString(key, defaultValue);
    }

    public void removeSetting(String key) {
        SharedPreferences.Editor editor = mSettingsShared.edit();
        editor.remove(key);
        editor.apply();
    }
}
