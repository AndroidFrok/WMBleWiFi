package com.winnnermicro.wmblewifi.ui;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Intent;
import android.graphics.Color;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.winnnermicro.blewifilibrary.model.BleWiFiScanResultItem;
import com.winnnermicro.wmblewifi.BleWiFiApp;
import com.winnnermicro.wmblewifi.R;
import com.winnnermicro.wmblewifi.constants.BleWiFiConstants;
import com.winnnermicro.wmblewifi.util.Utils;

import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.location.LocationManagerCompat;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import didikee.com.permissionshelper.PermissionsHelper;
import didikee.com.permissionshelper.permission.DangerousPermissions;

public class MainActivity extends AppCompatActivity implements SwipeRefreshLayout.OnRefreshListener {

    private static final long TIMEOUT_SCAN = 10000L;
    private static final int REQUEST_BLEWIFI = 0x10;
    private static final int MENU_SETTINGS = 0x1;

    private List<BleWiFiScanResultItem> scanResultItemList;
    private SwipeRefreshLayout refreshLayout;
    private ScanCallback mScanCallback;
    private ExecutorService executorService;
    private Future future;
    private ScanResultsAdapter scanResultsAdapter;

    private PermissionsHelper permissionsHelper;
    // app所需要的全部危险权限
    static final String[] PERMISSIONS = new String[]{
            DangerousPermissions.LOCATION,
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        checkPermissions();
    }
    private void init() {
/*
        Window window = this.getWindow();
        //After LOLLIPOP not translucent status bar
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        //Then call setStatusBarColor.
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(getResources().getColor(R.color.tableBack));
*/
        setActionBar();
        refreshLayout = findViewById(R.id.swiperefreshlayout);
        refreshLayout.setColorSchemeResources(R.color.colorAccent);
        refreshLayout.setOnRefreshListener(this);

        scanResultItemList = new LinkedList<BleWiFiScanResultItem>();
        RecyclerView recyclerView = (RecyclerView) findViewById(R.id.recycler_view);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        recyclerView.setLayoutManager(layoutManager);
        //添加分割线
        DividerItemDecoration dividerItemDecoration=new DividerItemDecoration(this, DividerItemDecoration.VERTICAL);
        dividerItemDecoration.setDrawable(this.getResources().getDrawable(R.drawable.custom_divider));
        recyclerView.addItemDecoration( dividerItemDecoration);

        scanResultsAdapter = new ScanResultsAdapter(scanResultItemList);
        recyclerView.setAdapter(scanResultsAdapter);

        mScanCallback = new ScanCallback();
        executorService = Executors.newSingleThreadExecutor();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        permissionsHelper.onDestroy();
    }

    private void checkPermissions() {
        permissionsHelper = new PermissionsHelper(this, PERMISSIONS, true);
        if (permissionsHelper.checkAllPermissions(PERMISSIONS)){
            permissionsHelper.onDestroy();
            //do nomarl
            init();
        }else {
            //申请权限
            permissionsHelper.startRequestNeedPermissions();
        }
        permissionsHelper.setonAllNeedPermissionsGrantedListener(new PermissionsHelper.onAllNeedPermissionsGrantedListener() {
            @Override
            public void onAllNeedPermissionsGranted() {
                init();
                Log.d("test","onAllNeedPermissionsGranted");
            }

            @Override
            public void onPermissionsDenied() {
                Toast.makeText(MainActivity.this, "获取位置权限失败，程序将关闭！", Toast.LENGTH_LONG).show();
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                MainActivity.this.finish();
                Log.d("test","onPermissionsDenied");
            }

            @Override
            public void hasLockForever() {
                Log.d("test","hasLockForever");
            }

            @Override
            public void onBeforeRequestFinalPermissions(PermissionsHelper helper) {
                Log.d("test","onBeforeRequestFinalPermissions");
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        permissionsHelper.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode == REQUEST_BLEWIFI) {
//            refreshLayout.setRefreshing(true);
//            scan();
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
        permissionsHelper.onActivityResult(requestCode, resultCode, data);
    }

    private void setActionBar(){
        ActionBar actionBar = getSupportActionBar();
        //以下代码用于去除阴影
        if(Build.VERSION.SDK_INT >= 21) {
            actionBar.setElevation(0);
        }
        actionBar.setTitle("设备列表");
        // 返回箭头（默认不显示）
        actionBar.setDisplayHomeAsUpEnabled(false);
        // 左侧图标点击事件使能
        actionBar.setHomeButtonEnabled(true);
        // 使左上角图标(系统)是否显示
        actionBar.setDisplayShowHomeEnabled(false);
        // 显示标题
        actionBar.setDisplayShowTitleEnabled(false);
        //显示自定义视图
        actionBar.setDisplayShowCustomEnabled(true);
        ImageButton imageButton = new ImageButton(this);
        imageButton.setBackgroundResource(R.drawable.setting_img);
        imageButton.setLayoutParams(new LinearLayout.LayoutParams(Utils.dpToPx(22,this), Utils.dpToPx(22, this)));
        imageButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        TextView textView = new TextView(this);
        textView.setText("设备列表");
        textView.setTextSize(2, 18);
        textView.setTextColor(getResources().getColor(R.color.textColorPrimary));
        if(Build.VERSION.SDK_INT  >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            textView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        }
        textView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout actionbarLayout = new LinearLayout(this);
        actionbarLayout.addView(textView);
        actionbarLayout.addView(imageButton);
        ActionBar.LayoutParams mP = new ActionBar.LayoutParams(ActionBar.LayoutParams.MATCH_PARENT,
                ActionBar.LayoutParams.WRAP_CONTENT);
        int leftMargin = Utils.dpToPx(10, this);
        mP.setMargins(leftMargin,0,leftMargin,0);
        actionBar.setCustomView(actionbarLayout,mP);
    }

/*    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(Menu.NONE, MENU_SETTINGS, 0, R.string.main_menu_settings);
        return super.onCreateOptionsMenu(menu);
    }
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        final int itemId = item.getItemId();
        if (itemId == MENU_SETTINGS) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }*/

    @Override
    protected void onStart() {
        super.onStart();

        refreshLayout.setRefreshing(true);
        scan();
    }

    private void gotoDevice(BluetoothDevice device) {
        Intent intent = new Intent(MainActivity.this, DeviceActivity.class);
        intent.putExtra(BleWiFiConstants.INTENT_KEY_BLE_DEVICE, device);
        startActivityForResult(intent, REQUEST_BLEWIFI);

        scanResultItemList.clear();
        scanResultsAdapter.notifyDataSetChanged();
    }

    private void scan() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        BluetoothLeScanner scanner = adapter.getBluetoothLeScanner();
        if (!adapter.isEnabled() || scanner == null) {
            Toast.makeText(this, com.winnnermicro.blewifilibrary.R.string.main_bt_disable_msg, Toast.LENGTH_SHORT).show();
            refreshLayout.setRefreshing(false);
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Check location enable
            LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            boolean locationEnable = locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager);
            if (!locationEnable) {
                Toast.makeText(this, com.winnnermicro.blewifilibrary.R.string.main_location_disable_msg, Toast.LENGTH_SHORT).show();
                refreshLayout.setRefreshing(false);
                return;
            }
        }

        scanResultItemList.clear();
        long mScanStartTime = SystemClock.elapsedRealtime();
        scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                mScanCallback);
        future = executorService.submit(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                    break;
                }

                long scanCost = SystemClock.elapsedRealtime() - mScanStartTime;
                if (scanCost > TIMEOUT_SCAN) {
                    break;
                }

                onIntervalScanUpdate(false);
            }

            BluetoothLeScanner inScanner = BluetoothAdapter.getDefaultAdapter().getBluetoothLeScanner();
            if (inScanner != null) {
                inScanner.stopScan(mScanCallback);
            }
            onIntervalScanUpdate(true);
        });
    }

    private void stopScan() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        BluetoothLeScanner scanner = adapter.getBluetoothLeScanner();
        if (scanner != null) {
            scanner.stopScan(mScanCallback);
        }
        if (future != null) {
            future.cancel(true);
        }
    }
    private void onIntervalScanUpdate(boolean over) {
        runOnUiThread(() -> {
            scanResultsAdapter.notifyDataSetChanged();

            if (over) {
                refreshLayout.setRefreshing(false);
            }
        });
    }

    @Override
    public void onRefresh() {
        scan();
    }

    private class ScanCallback extends android.bluetooth.le.ScanCallback {

        @Override
        public void onScanFailed(int errorCode) {
            super.onScanFailed(errorCode);
        }

        @Override
        public void onBatchScanResults(List<ScanResult> results) {
            for (ScanResult result : results) {
                onLeScan(result);
            }
        }

        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            onLeScan(result);
        }

        private void onLeScan(ScanResult scanResult) {
            String orgId = "";
            try {
                BleWiFiApp mApp = (BleWiFiApp)MainActivity.this.getApplication();
                orgId = mApp.getSettingString(BleWiFiConstants.APP_SETTINGS_KEY_ORG_ID, "");
//                mApp.removeSetting(BleWiFiConstants.APP_SETTINGS_KEY_ORG_ID);
//                mApp.removeSetting(BleWiFiConstants.APP_SETTINGS_KEY_ORG_ID);
            } catch (Exception e) {
                e.printStackTrace();
            }
            BleWiFiScanResultItem item = new BleWiFiScanResultItem(scanResult);
            String itemOrgid = String.format("%04X", item.getOrgId());
            if(!scanResultItemList.contains(item) && (orgId.isEmpty() || orgId.equals(itemOrgid))) {
                scanResultItemList.add(item);
            }
        }
    }

    private class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
//        TextView tvMac;
        TextView tvName;
        BluetoothDevice device;
        public ViewHolder(View view) {
            super(view);
            tvName = (TextView) view.findViewById(R.id.text1);
//            tvMac = (TextView) view.findViewById(android.R.id.text2);
            view.setOnClickListener(this);
        }

        @Override
        public void onClick(View v) {
            stopScan();
            gotoDevice(device);
        }
    }
    private class ScanResultsAdapter extends RecyclerView.Adapter<ViewHolder>{
        private List<BleWiFiScanResultItem> mScanList;


        public ScanResultsAdapter(List<BleWiFiScanResultItem> scanList) {
            mScanList = scanList;
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = getLayoutInflater().inflate(R.layout.scan_item, parent, false);
            ViewHolder holder = new ViewHolder(view);
            return holder;
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            BleWiFiScanResultItem bleScanItem = mScanList.get(position);
            holder.device = bleScanItem.getScanResult().getDevice();
            if(bleScanItem.getName() == null || bleScanItem.getName().isEmpty()) {
                holder.tvName.setText(bleScanItem.getMac());
            }
            else {
                holder.tvName.setText(bleScanItem.getName());
            }
        }

        @Override
        public int getItemCount() {
            return mScanList.size();
        }
    }
}
