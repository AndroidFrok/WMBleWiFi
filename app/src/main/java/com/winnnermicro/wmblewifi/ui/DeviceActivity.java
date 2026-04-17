package com.winnnermicro.wmblewifi.ui;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.le.BluetoothLeScanner;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.winnnermicro.blewifilibrary.BleWiFiCallback;
import com.winnnermicro.blewifilibrary.BleWiFiClient;
import com.winnnermicro.blewifilibrary.model.BleWiFiBaseResult;
import com.winnnermicro.blewifilibrary.model.BleWiFiConfigStaResult;
import com.winnnermicro.blewifilibrary.model.BleWiFiStaParams;
import com.winnnermicro.wmblewifi.R;
import com.winnnermicro.wmblewifi.constants.BleWiFiConstants;
import com.winnnermicro.wmblewifi.util.LogHelper;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.core.location.LocationManagerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class DeviceActivity extends ShowHomeActivity  implements View.OnClickListener{

    private final LogHelper mLog = new LogHelper(getClass());

    private BluetoothDevice mDevice;
    private BleWiFiClient mBleWiFiClient;
    private Button mConfigBtn;
    private AutoCompleteTextView mTxtSsid;
    private EditText mTxtPassword;
    private List<String> mApList;
    private WifiManager mWifiManager;
    private ArrayAdapter<String> mApAdapter;
    private RecyclerView mMsgView;
    private MyMessageAdapter mMsgAdapter;
    private List<LogModel> mMsgList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_device);

        mWifiManager = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        mDevice = getIntent().getParcelableExtra(BleWiFiConstants.INTENT_KEY_BLE_DEVICE);
        assert mDevice != null;
        mBleWiFiClient = new BleWiFiClient(getApplicationContext(), mDevice);
        mBleWiFiClient.setBleWiFiCallback(new MyBleWifiCallback());

        mConfigBtn = findViewById(R.id.btn_config);
        mConfigBtn.setOnClickListener(this);
        mTxtSsid = findViewById(R.id.txt_ssid);
        mTxtSsid.setText(getWIFISSID());
        mTxtSsid.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                // et.getCompoundDrawables()得到一个长度为4的数组，分别表示左右上下四张图片
                Drawable drawable = mTxtSsid.getCompoundDrawables()[2];
                //如果右边没有图片，不再处理
                if (drawable == null)
                    return false;
                //如果不是按下事件，不再处理
                if (event.getAction() != MotionEvent.ACTION_UP)
                    return false;
                if (event.getX() > mTxtSsid.getWidth()
                        - mTxtSsid.getPaddingRight()
                        - drawable.getIntrinsicWidth()){
                    onRefreshApClick();
                }
                return false;
            }
        });

        mTxtPassword = findViewById(R.id.txt_password);

        mApList = new LinkedList<>();
        mApAdapter = new ArrayAdapter<>(DeviceActivity.
                this, android.R.layout.simple_dropdown_item_1line, mApList);
        mTxtSsid.setAdapter(mApAdapter);

        mMsgView = findViewById(R.id.recycler_msg_view);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        mMsgView.setLayoutManager(layoutManager);
        mMsgList = new ArrayList<>();
        mMsgAdapter = new MyMessageAdapter(mMsgList);
        mMsgView.setAdapter(mMsgAdapter);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mBleWiFiClient != null) {
            mBleWiFiClient.close();
            mBleWiFiClient = null;
        }
    }

    private void connect() {
        mBleWiFiClient.connect();
        ShowMessage(LogState.LogStateDoing, "连接设备中...");
    }

    @Override
    public void onClick(View v) {
        InputMethodManager imm = (InputMethodManager) this.getSystemService(Context.INPUT_METHOD_SERVICE);
        //隐藏软键盘 //
        imm.hideSoftInputFromWindow(mTxtPassword.getWindowToken(), 0);
        if (v == mConfigBtn) {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            BluetoothLeScanner scanner = adapter.getBluetoothLeScanner();
            if (!adapter.isEnabled() || scanner == null) {
                Toast.makeText(this, com.winnnermicro.blewifilibrary.R.string.main_bt_disable_msg, Toast.LENGTH_SHORT).show();
                return;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Check location enable
                LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
                boolean locationEnable = locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager);
                if (!locationEnable) {
                    Toast.makeText(this, com.winnnermicro.blewifilibrary.R.string.main_location_disable_msg, Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            mConfigBtn.setEnabled(false);
            connect();
        }
    }
    public String getWIFISSID() {
        String ssid="unknown id";

        if (Build.VERSION.SDK_INT==Build.VERSION_CODES.O_MR1){

            ConnectivityManager connManager = (ConnectivityManager) getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            assert connManager != null;
            NetworkInfo networkInfo = connManager.getActiveNetworkInfo();
            if (networkInfo.isConnected()) {
                if (networkInfo.getExtraInfo()!=null){
                    return networkInfo.getExtraInfo().replace("\"","");
                }
            }
        }
        else {
            assert mWifiManager != null;
            WifiInfo info = mWifiManager.getConnectionInfo();

            ssid = info.getSSID();
            if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length() >= 2) {
                ssid = ssid.substring(1, ssid.length() - 1);
            }
            return ssid;
        }
        return ssid;
    }
    private void onRefreshApClick(){
        if (!mWifiManager.isWifiEnabled()) {
            Toast.makeText(this, "wifi is disable.", Toast.LENGTH_SHORT).show();
            return;
        }
//        mWifiManager.startScan();
        List<ScanResult> results = mWifiManager.getScanResults();
        if (results != null) {
            mApList.clear();
            for (ScanResult result : results) {
                if(!mApList.contains(result.SSID)){
                    mApList.add(result.SSID);
                }
            }
            mApAdapter.notifyDataSetChanged();
        }
        else{
            Toast.makeText(this, "AP ScanResult list is null", Toast.LENGTH_SHORT).show();
            return;
        }

        int count = mApList.size();
        if(count <= 0){
            Toast.makeText(this, "AP ScanResult list is empty", Toast.LENGTH_SHORT).show();
            return;
        }

        int checkedItem = -1;
        String inputSsid = mTxtSsid.getText() == null ? "" : mTxtSsid.getText().toString();
        final String[] wifiSSIDs = new String[count];
        for (int i = 0; i < count; i++) {
            String ssid = mApList.get(i);
            wifiSSIDs[i] = ssid;
            if (inputSsid.equals(ssid)) {
                checkedItem = i;
            }
        }

        new AlertDialog.Builder(this)
                .setSingleChoiceItems(wifiSSIDs, checkedItem, (dialog, which) -> {
                    mTxtSsid.setText(mApList.get(which));
                    dialog.dismiss();
                })
                .show();
    }

    private void ShowMessage(LogState state, String message) {
        mLog.i(message);
        runOnUiThread(() -> {
            if(state != LogState.LogStateDoing && mMsgList.size() > 0){
                LogModel lm = mMsgList.get(mMsgList.size() - 1);
                if(lm.state == LogState.LogStateDoing){
                    mMsgList.remove(lm);
                }
            }
            LogModel logModel = new LogModel();
            logModel.message = message;
            logModel.state = state;
            mMsgList.add(logModel);
            mMsgAdapter.notifyDataSetChanged();
            mMsgView.scrollToPosition(mMsgList.size() - 1);
        });
    }

    private void onGattConnected() {
    }

    private void onGattDisconnected() {
        mConfigBtn.setEnabled(true);
    }

    private void onGattServicesDiscovered() {
        runOnUiThread(() -> {
//            BleWiFiStaParams params = new BleWiFiStaParams();
//            params.setSsid(mTxtSsid.getText().toString());
//            params.setPassword(mTxtPassword.getText().toString());
//            mBleWiFiClient.configureSta(params);
            mBleWiFiClient.negotiateSecretKey();
            ShowMessage(LogState.LogStateDoing, "秘钥交换中...");
        });
    }

    private void onNegotiateSecretKeySuccess(){
        runOnUiThread(() -> {
            BleWiFiStaParams params = new BleWiFiStaParams();
            params.setSsid(mTxtSsid.getText().toString());
            params.setPassword(mTxtPassword.getText().toString());
            mBleWiFiClient.configureSta(params);
            ShowMessage(LogState.LogStateDoing, "配置设备中...");
        });
    }
    private class MyBleWifiCallback implements BleWiFiCallback{

        @Override
        public void onConnected(BleWiFiClient client) {
            ShowMessage(LogState.LogStateSuccess, "连接设备成功");
            onGattConnected();
            ShowMessage(LogState.LogStateDoing, "发现服务中...");
        }

        @Override
        public void onDisconnected(BleWiFiClient client) {
            ShowMessage(LogState.LogStateFail, "设备连接已断开");
            onGattDisconnected();
        }

        @Override
        public void onServicesDiscovered(BleWiFiClient client) {
            ShowMessage(LogState.LogStateSuccess, "发现服务成功");
            onGattServicesDiscovered();
        }

        @Override
        public void onConfigureStaResult(BleWiFiClient client, BleWiFiConfigStaResult result) {
            if(result.getStatus() == BleWiFiBaseResult.STATUS_SUCCESS) {
                ShowMessage(LogState.LogStateSuccess, "配置设备成功");
                ShowMessage(LogState.LogStateSuccess, String.format("Mac: %s", result.getMac()));
                ShowMessage(LogState.LogStateSuccess, String.format("IP Address: %s", result.getIpAddress()));
            }
            else{
                ShowMessage(LogState.LogStateFail, "配置设备失败，" + getMessage(result.getStatus()));
            }
            mConfigBtn.setEnabled(true);
        }

        @Override
        public void onError(BleWiFiClient client, int errCode) {
            ShowMessage(LogState.LogStateFail, "配置设备失败，" + getMessage(errCode));
            mConfigBtn.setEnabled(true);
        }

        @Override
        public void onNegotiateSecretKeyResult(BleWiFiClient client, BleWiFiBaseResult result) {
            if(result.getStatus() == BleWiFiBaseResult.STATUS_SUCCESS){
                ShowMessage(LogState.LogStateSuccess, "秘钥交换成功");
                onNegotiateSecretKeySuccess();
            }
            else{
                ShowMessage(LogState.LogStateFail, "秘钥交换失败，" + getMessage(result.getStatus()));
                mConfigBtn.setEnabled(true);
            }
        }

        @Override
        public void onDebugMessage(String msg) {
            Log.d("BleWiFi_Debug", msg);
        }

        private String getMessage(int msgId){
            String ret = "";
            switch (msgId){
                case BleWiFiBaseResult.STATUS_INVALID_PARAMS:
                    ret = "参数错误";
                    break;
                case BleWiFiBaseResult.STATUS_PASSWORD:
                    ret = "密码错误";
                    break;
                case BleWiFiBaseResult.STATUS_DHCP_IP:
                    ret = "获取IP地址失败";
                    break;
                case BleWiFiBaseResult.STATUS_WIFI_SCAN:
                    ret = "扫描失败";
                    break;
                case BleWiFiBaseResult.STATUS_NEGOTIATE_SECRET_KEY:
                    ret = "秘钥交换失败";
                    break;
                case BleWiFiBaseResult.STATUS_GATT_WRITE:
                    ret = "发送数据失败";
                    break;
                case BleWiFiBaseResult.STATUS_TIMEOUT:
                    ret = "超时";
                    break;
                case BleWiFiBaseResult.STATUS_BT_POWER_OFF:
                    ret = "蓝牙未打开";
                    break;
                case BleWiFiBaseResult.STATUS_LOCATION_DISABLE:
                    ret = "定位未打开";
                    break;
            }
            return ret;
        }
    }

    private class MsgViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        AppCompatImageView imageView;
        public MsgViewHolder(View view) {
            super(view);
            tvName = view.findViewById(R.id.text1);
            imageView = view.findViewById(R.id.imageView1);
        }
    }
    private class MyMessageAdapter extends RecyclerView.Adapter<MsgViewHolder>{

        private List<LogModel> msgList = null;

        MyMessageAdapter(List<LogModel> list){
            this.msgList = list;
        }
        @NonNull
        @Override
        public MsgViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = getLayoutInflater().inflate(R.layout.message_item, parent, false);
            MsgViewHolder holder = new MsgViewHolder(view);
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull MsgViewHolder holder, int position) {
            LogModel msg = msgList.get(position);
            switch (msg.state){
                case LogStateFail:
                    holder.imageView.setImageDrawable(getResources().getDrawable(R.drawable.fail));
                    break;
                case LogStateDoing:
                    holder.imageView.setImageDrawable(getResources().getDrawable(R.drawable.refresh));
//                    Animation animation = new RotateAnimation(0, 359);
//                    animation.setDuration(2000);
//                    animation.setRepeatCount(-1);//动画的反复次数
//                    animation.setFillAfter(true);//设置为true，动画转化结束后被应用
                    Animation animation = AnimationUtils.loadAnimation(DeviceActivity.this, R.anim.rotate_anim);
                    holder.imageView.startAnimation(animation);
                    break;
                default:
                    holder.imageView.setImageDrawable(getResources().getDrawable(R.drawable.success));
                    break;
            }
            holder.tvName.setText(msg.message);
        }

        @Override
        public int getItemCount() {
            return msgList.size();
        }
    }

    private enum LogState{
        LogStateSuccess,
        LogStateFail,
        LogStateDoing;
    }

    private class LogModel{
        public LogState state;
        public String message;
    }
}
