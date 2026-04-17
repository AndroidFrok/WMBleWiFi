package com.winnnermicro.wmblewifi.ui;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import com.winnnermicro.blewifilibrary.BleWiFiClient;
import com.winnnermicro.wmblewifi.BleWiFiApp;
import com.winnnermicro.wmblewifi.R;
import com.winnnermicro.wmblewifi.constants.BleWiFiConstants;

import androidx.annotation.Nullable;
import androidx.preference.EditTextPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

public class SettingsActivity extends ShowHomeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.settings, new SettingsActivity.SettingsFragment())
                .commit();
    }

    public static class SettingsFragment extends PreferenceFragmentCompat implements Preference.OnPreferenceChangeListener {
        private BleWiFiApp mApp;
        private EditTextPreference mBleOrgIdPreference;
        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.settings_frame, rootKey);
        }

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            mApp = (BleWiFiApp)getActivity().getApplication();

            try {
                PackageManager packageManager = requireActivity().getPackageManager();
                PackageInfo pi = packageManager.getPackageInfo(requireActivity().getPackageName(), 0);
                findPreference(getString(R.string.settings_app_ver_key)).setSummary(pi.versionName);
                findPreference(getString(R.string.settings_blewifi_ver_key)).setSummary(BleWiFiClient.VERSION);
            } catch (PackageManager.NameNotFoundException e) {
                e.printStackTrace();
            }

            mBleOrgIdPreference = findPreference(getString(R.string.settings_org_id_key));
            mBleOrgIdPreference.setOnPreferenceChangeListener(this);
            String orgId;
            try {
                orgId = mApp.getSettingString(BleWiFiConstants.APP_SETTINGS_KEY_ORG_ID, "");
                mBleOrgIdPreference.setSummary(orgId);
                mBleOrgIdPreference.setText(orgId);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        @Override
        public boolean onPreferenceChange(Preference preference, Object newValue) {
            if(preference == mBleOrgIdPreference){
                String orgIdStr = newValue.toString();
                if(orgIdStr.isEmpty()){
                    mBleOrgIdPreference.setSummary("");
                    mBleOrgIdPreference.setText("");
                    mApp.putSettingString(BleWiFiConstants.APP_SETTINGS_KEY_ORG_ID, "");
                    return true;
                }
                int orgId = 0;
                try {
                    orgId = Integer.parseInt(orgIdStr, 16);
                } catch (NumberFormatException e) {
                    e.printStackTrace();
                    Toast.makeText(requireActivity(), R.string.settings_org_id_invalid_msg, Toast.LENGTH_SHORT).show();
                    return false;
                }
                if(orgId < 0 || orgId > 0xFFFF)
                {
                    Toast.makeText(requireActivity(), R.string.settings_org_id_invalid_range_msg, Toast.LENGTH_SHORT).show();
                    return false;
                }
                mBleOrgIdPreference.setSummary(String.format("%04X", orgId));
                mBleOrgIdPreference.setText(String.format("%04X", orgId));
                mApp.putSettingString(BleWiFiConstants.APP_SETTINGS_KEY_ORG_ID, String.format("%04X", orgId));
                return true;
            }
            return false;
        }
    }
}
