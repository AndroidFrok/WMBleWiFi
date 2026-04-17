package com.winnnermicro.blewifilibrary;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.content.Context;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.winnnermicro.blewifilibrary.constants.ConfigInfo;
import com.winnnermicro.blewifilibrary.data.MessageEncode;
import com.winnnermicro.blewifilibrary.data.MessagePacket;
import com.winnnermicro.blewifilibrary.model.BleWiFiConfigStaResult;
import com.winnnermicro.blewifilibrary.model.BleWiFiNegotiateSecretKeyResult;
import com.winnnermicro.blewifilibrary.model.BleWiFiStaParams;
import com.winnnermicro.blewifilibrary.model.BleWiFiBaseResult;
import com.winnnermicro.blewifilibrary.utils.HexUtils;
import com.winnnermicro.blewifilibrary.utils.RSAUtils;

import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import androidx.core.location.LocationManagerCompat;

public class BleWiFiClient {
//    public static final String VERSION = BuildConfig.VERSION_NAME;
    public static final String VERSION = "10";
    private static final String TAG = "BleWiFiClient";
    private Context mContext;
    private BluetoothDevice mDevice;
    private ExecutorService mThreadPool;
    private BluetoothGatt mGatt;
    private BluetoothGattCharacteristic mWriteChar;
    private final Object mWriteLock;
    private BluetoothGattCharacteristic mNotifyChar;

    private BluetoothGattCallback mInnerGattCallback;
    private volatile BleWiFiCallback mBleWifiCallback;
    private MessageEncode messageEncode;
    private Handler mUIHandler;

    private LinkedBlockingQueue<Integer> mAck;
    private AtomicInteger mCharacterChanged;
    private AtomicInteger mSendSequence;
    private AtomicInteger mRecvSequence;
    private boolean mEncrypt = false;
    private boolean mNeedAck = false;
    private MessageEncode mRecvMessages = null;

    private Map<String, Object> mRsaKeyMap;
    private byte[] mAesKey;
    private Future mCurrentFuture;

    private Timer mTimer;
    private TimerTask mTimerTask;
    private AtomicInteger mTimerCnt;
    private long time_last = 0;
    private int retry = 5;

    public BleWiFiClient(Context context, BluetoothDevice device){
        mContext = context;
        mDevice = device;

        mInnerGattCallback = new InnerGattCallback();
        mThreadPool = Executors.newSingleThreadExecutor();
        mUIHandler = new Handler(Looper.getMainLooper());
        mAck = new LinkedBlockingQueue<>();
        mWriteLock = new Object();
        mCharacterChanged = new AtomicInteger(0);

        mTimerCnt = new AtomicInteger(0);
    }
    private void doTimerTask()
    {
        int cnt = mTimerCnt.getAndDecrement();
        onDebugMessage("timeout " + cnt);
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        BluetoothLeScanner scanner = adapter.getBluetoothLeScanner();
        if (!adapter.isEnabled() || scanner == null) {
            //Toast.makeText(this, R.string.main_bt_disable_msg, Toast.LENGTH_SHORT).show();
            onError(BleWiFiBaseResult.STATUS_BT_POWER_OFF);
            if (mGatt != null) {
                mGatt.close();
                mGatt = null;
            }
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && BleWiFiClient.this.mContext != null) {
            // Check location enable
            LocationManager locationManager = (LocationManager) BleWiFiClient.this.mContext.getSystemService(BleWiFiClient.this.mContext.LOCATION_SERVICE);
            boolean locationEnable = locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager);
            if (!locationEnable) {
                //Toast.makeText(this, R.string.main_location_disable_msg, Toast.LENGTH_SHORT).show();
                onError(BleWiFiBaseResult.STATUS_LOCATION_DISABLE);
                if (mGatt != null) {
                    mGatt.close();
                    mGatt = null;
                }
                return;
            }
        }
        if(cnt <= 1)
        {
            onError(BleWiFiBaseResult.STATUS_TIMEOUT);
            if (mGatt != null) {
                mGatt.close();
                mGatt = null;
            }
        }
    }
    private void startTimer(int cnt)
    {
        mTimerTask = new TimerTask(){
            @Override
            public void run() {
                doTimerTask();
            }
        };
        mTimer = new Timer();
        mTimerCnt.set(cnt);
        mTimer.schedule(mTimerTask,1000, 1000);
    }
    private void cancelTimer(){
        if(mTimerTask != null) {
            mTimer.cancel();
            mTimerTask = null;
        }
    }
    private void innerConnect() {
        if(retry <= 0) {
            return;
        }
        time_last = System.currentTimeMillis();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mGatt = mDevice.connectGatt(mContext, false, mInnerGattCallback, BluetoothDevice.TRANSPORT_LE);
        } else {
            mGatt = mDevice.connectGatt(mContext, false, mInnerGattCallback);
        }
    }
    public synchronized void connect() {
        if (mThreadPool == null) {
            throw new IllegalStateException("The Client has closed");
        }
        if (mGatt != null) {
            mGatt.close();
            mGatt = null;
        }
        retry = 5;
        innerConnect();
    }
    public void configureSta(final BleWiFiStaParams params) {
        mCurrentFuture = mThreadPool.submit(new ThrowableRunnable() {
            @Override
            void execute() {
                if(!__configureSta(params))
                {
                     BleWiFiClient.this.onError(BleWiFiBaseResult.STATUS_GATT_WRITE);
                }
                else
                {
                    startTimer(50);
                }
            }
        });
    }
    public void negotiateSecretKey() {
        mCurrentFuture = mThreadPool.submit(new ThrowableRunnable() {
            @Override
            void execute() {
                if(!__negotiateSecretKey())
                {
                    BleWiFiClient.this.onError(BleWiFiBaseResult.STATUS_GATT_WRITE);
                }
                else
                {
                    startTimer(5);
                }
            }
        });
    }
    private boolean __configureSta(BleWiFiStaParams params) {
        try {
            Log.d(TAG, "[CONFIG_STA] ====== 开始配置STA ======");
            Log.d(TAG, "[CONFIG_STA] SSID: " + params.getSsid() + ", BSSID: " + params.getBssid()
                    + ", 密码长度: " + (params.getPassword() != null ? params.getPassword().length() : 0));
            if(!dataPrepare(params))
            {
                Log.e(TAG, "[CONFIG_STA] dataPrepare 失败");
                return false;
            }
            Log.d(TAG, "[CONFIG_STA] dataPrepare 成功, 数据包数量: " + messageEncode.getMessagePacketList().size()
                    + ", 加密: " + mEncrypt + ", 需要ACK: " + mNeedAck);
            int packetIndex = 0;
            for (MessagePacket messagePacket : messageEncode.getMessagePacketList()) {
                int seq = mSendSequence.getAndIncrement();
                messagePacket.buildPacket(seq, mNeedAck);
                Log.d(TAG, String.format(Locale.ENGLISH,
                        "[CONFIG_STA] 发送数据包[%d/%d] cmd=0x%02X seq=%d flag=0x%02X no=%d payloadLen=%d",
                        packetIndex + 1, messageEncode.getMessagePacketList().size(),
                        messagePacket.cmd & 0xFF, seq, messagePacket.flag & 0xFF,
                        messagePacket.no & 0xFF, messagePacket.payload != null ? messagePacket.payload.length : 0));
                Log.d(TAG, "[CONFIG_STA] 完整数据包: " + HexUtils.formatHexString(messagePacket.packageInfo, ' '));
                if(!gattWrite(messagePacket.packageInfo)){
                    Log.e(TAG, "[CONFIG_STA] gattWrite 失败, seq=" + seq);
                    return false;
                }

                if(mNeedAck)
                {
                    if(!receiveAck(seq)){
                        Log.e(TAG, "[CONFIG_STA] receiveAck 失败, seq=" + seq);
                        return false;
                    }
                    Log.d(TAG, "[CONFIG_STA] ACK确认成功, seq=" + seq);
                }
                packetIndex++;
            }
            Log.d(TAG, "[CONFIG_STA] ====== STA配置数据发送完成 ======");
            return true;
        }
        catch(Exception ex){
            Log.e(TAG, "__configureSta: excpiton " + ex.getMessage());
            return false;
        }
    }
    private boolean __negotiateSecretKey(){
        messageEncode = new MessageEncode();
        try{
            Log.d(TAG, "[KEY_EXCHANGE] ====== 开始密钥协商 ======");
            mRsaKeyMap = RSAUtils.initKey();
            byte[] pubKey = RSAUtils.getPublicKey(mRsaKeyMap);
            Log.d(TAG, "[KEY_EXCHANGE] 生成RSA公钥, 长度: " + (pubKey != null ? pubKey.length : 0));
            Log.d(TAG, "[KEY_EXCHANGE] RSA公钥数据: " + HexUtils.formatHexString(pubKey, ' '));
            messageEncode.putBytesValue(MessagePacket.PACKET_TLV_TYPE_PUB_KEY, pubKey);
            messageEncode.encode((byte)MessagePacket.PACKET_CMD_KEY_EXCHANGE, false, mAesKey);
            Log.d(TAG, "[KEY_EXCHANGE] 编码完成, 数据包数量: " + messageEncode.getMessagePacketList().size()
                    + ", 需要ACK: " + mNeedAck);
            int packetIndex = 0;
            for (MessagePacket messagePacket : messageEncode.getMessagePacketList()) {
                int seq = mSendSequence.getAndIncrement();
                messagePacket.buildPacket(seq, mNeedAck);
                Log.d(TAG, String.format(Locale.ENGLISH,
                        "[KEY_EXCHANGE] 发送数据包[%d/%d] cmd=0x%02X seq=%d flag=0x%02X no=%d payloadLen=%d",
                        packetIndex + 1, messageEncode.getMessagePacketList().size(),
                        messagePacket.cmd & 0xFF, seq, messagePacket.flag & 0xFF,
                        messagePacket.no & 0xFF, messagePacket.payload != null ? messagePacket.payload.length : 0));
                Log.d(TAG, "[KEY_EXCHANGE] 完整数据包: " + HexUtils.formatHexString(messagePacket.packageInfo, ' '));
                if(!gattWrite(messagePacket.packageInfo)){
                    Log.e(TAG, "[KEY_EXCHANGE] gattWrite 失败, seq=" + seq);
                    return false;
                }

                if(mNeedAck)
                {
                    if(!receiveAck(seq)){
                        Log.e(TAG, "[KEY_EXCHANGE] receiveAck 失败, seq=" + seq);
                        return false;
                    }
                    Log.d(TAG, "[KEY_EXCHANGE] ACK确认成功, seq=" + seq);
                }
                packetIndex++;
            }
            Log.d(TAG, "[KEY_EXCHANGE] ====== 密钥协商数据发送完成 ======");
            return true;
        }
        catch (Exception ex){
            Log.e(TAG, "[KEY_EXCHANGE] 异常: " + ex.getMessage());
            ex.printStackTrace();
            return false;
        }
    }
    private boolean receiveAck(int sequence) {
        try {
//            int ack = mAck.take();
            Integer ack = mAck.poll(ConfigInfo.MAX_ACK_TIMEOUT, TimeUnit.SECONDS);
            if(ack == null)
            {
                return false;
            }
            return ack.intValue() == sequence;
        } catch (InterruptedException e) {
            e.printStackTrace();
            Thread.currentThread().interrupt();
            return false;
        }
    }
    /**
     * 传输内容准备
     */
    private boolean dataPrepare(BleWiFiStaParams params) throws UnsupportedEncodingException {
        byte apSSID = 1;
        byte apPASSWD = 2;
        byte apBSSID = 3;
        String bssid = params.getBssid();
        String ssid = params.getSsid();
        String psw = params.getPassword();

        Log.d(TAG, "[DATA_PREPARE] 准备配网数据");
        Log.d(TAG, "[DATA_PREPARE] SSID: " + ssid + ", BSSID: " + bssid
                + ", 密码: " + (psw != null && !psw.isEmpty() ? "****" : "(空)"));

        if((bssid == null || bssid.isEmpty()) && (ssid == null || ssid.isEmpty())){
            Log.e(TAG, "[DATA_PREPARE] SSID和BSSID都为空, 无法配网");
            return false;
        }

//        Collator collator = Collator.getInstance(Locale.CHINA);
        messageEncode = new MessageEncode();
        if (!(ssid == null || ssid.isEmpty())){
            int ssidByteLen = ssid.getBytes("UTF-8").length;
            if(ssidByteLen > ConfigInfo.MAX_LENGHT_SSID){
                Log.e(TAG, "[DATA_PREPARE] SSID过长: " + ssidByteLen + " > " + ConfigInfo.MAX_LENGHT_SSID);
                return false;
            }
            Log.d(TAG, "[DATA_PREPARE] TLV[0x01] SSID: " + ssid + " (字节长度: " + ssidByteLen + ")");
            messageEncode.putStringValue(apSSID,ssid);
        }
        if (!(psw == null || psw.isEmpty())){
            int pswByteLen = psw.getBytes().length;
            if(pswByteLen > ConfigInfo.MAX_LENGHT_PWD){
                Log.e(TAG, "[DATA_PREPARE] 密码过长: " + pswByteLen + " > " + ConfigInfo.MAX_LENGHT_PWD);
                return false;
            }
            Log.d(TAG, "[DATA_PREPARE] TLV[0x02] 密码长度: " + pswByteLen);
            messageEncode.putStringValue(apPASSWD, psw);
        }
        if (!(bssid == null || bssid.isEmpty())){
            byte[] bssidBytes = new byte[6];
            if(macString2byte(bssid, bssidBytes))
            {
                Log.d(TAG, "[DATA_PREPARE] TLV[0x03] BSSID: " + HexUtils.formatHexString(bssidBytes, ':'));
                messageEncode.putBytesValue(apBSSID,bssidBytes);
            }
            else {
                Log.w(TAG, "[DATA_PREPARE] BSSID格式转换失败: " + bssid);
            }
        }

        //message编码
        Log.d(TAG, "[DATA_PREPARE] 开始编码, cmd=0x0A, 加密=" + mEncrypt);
        messageEncode.encode((byte)MessagePacket.PACKET_CMD_CONFIG_STA, mEncrypt, mAesKey);
        Log.d(TAG, "[DATA_PREPARE] 编码完成, 分包数量: " + messageEncode.getMessagePacketList().size());
        return true;
    }

    private synchronized boolean gattWrite(byte[] data) throws InterruptedException {
        synchronized (mWriteLock) {
            Log.d(TAG, "[GATT_WRITE] 写入特征值 " + (mWriteChar != null ? mWriteChar.getUuid() : "null"));
            Log.d(TAG, "[GATT_WRITE] 写入数据(" + (data != null ? data.length : 0) + "字节): "
                    + HexUtils.formatHexString(data, ' '));
            onDebugMessage(">>>: "+HexUtils.formatHexString(data, ','));
            mWriteChar.setValue(data);
            if(!mGatt.writeCharacteristic(mWriteChar)) {
                Log.e(TAG, "[GATT_WRITE] writeCharacteristic 返回 false");
                return false;
            }
            mWriteLock.wait(5000);
            int n = mCharacterChanged.getAndDecrement();
            if(n == 0)
            {
                mCharacterChanged.getAndIncrement();
                Log.e(TAG, "[GATT_WRITE] 写入超时, 未收到onCharacteristicWrite回调");
                return false;
            }
            Log.d(TAG, "[GATT_WRITE] 写入成功");
        }
        return true;
    }

    public synchronized void close() {
        if (mThreadPool != null) {
            mThreadPool.shutdownNow();
            mThreadPool = null;
        }
        if (mGatt != null) {
            mGatt.close();
            mGatt = null;
        }
        if (mAck != null) {
            mAck.clear();
            mAck = null;
        }
        mInnerGattCallback = null;
        mBleWifiCallback = null;
        mContext = null;
        mDevice = null;
        mNotifyChar = null;
        mWriteChar = null;
    }

    public void setBleWiFiCallback(BleWiFiCallback callback)
    {
        mBleWifiCallback = callback;
    }

    private void onConnected() {
        startTimer(10);
        if (mBleWifiCallback != null) {
            mBleWifiCallback.onConnected(this);
        }
    }
    private void onDisconnected(){
        cancelTimer();
        if(System.currentTimeMillis() - time_last < 3000) {
            retry--;
            innerConnect();
            return;
        }
        if(mCurrentFuture != null)
        {
            if(!mCurrentFuture.isDone()){
                mCurrentFuture.cancel(true);
            }
        }
        mUIHandler.post(() -> {
            if (mBleWifiCallback != null) {
                mBleWifiCallback.onDisconnected(this);
            }
        });
    }
    private void onServicesCharsDiscovered(){
        cancelTimer();
        if (mBleWifiCallback != null) {
            mBleWifiCallback.onServicesDiscovered(BleWiFiClient.this);
        }
    }
    private void onError(final int errCode) {
        cancelTimer();
        mUIHandler.post(() -> {
            if (mBleWifiCallback != null) {
                mBleWifiCallback.onError(this, errCode);
            }
            if (mGatt != null) {
                mGatt.close();
                mGatt = null;
            }
        });
    }
    private void onConfigStaResult(final BleWiFiConfigStaResult result) {
        cancelTimer();
        mUIHandler.post(() -> {
            if (mBleWifiCallback != null) {
                mBleWifiCallback.onConfigureStaResult(this, result);
            }
            if (mGatt != null) {
                mGatt.close();
                mGatt = null;
            }
        });
    }
    private void onNegotiateSecretKeyResult(final BleWiFiBaseResult result) {
        cancelTimer();
        mUIHandler.post(() -> {
            if (mBleWifiCallback != null) {
                mBleWifiCallback.onNegotiateSecretKeyResult(this, result);
            }
        });
    }
    private void  onDebugMessage(String msg){
        mUIHandler.post(() -> {
            if (mBleWifiCallback != null) {
                mBleWifiCallback.onDebugMessage(msg);
            }
        });
    }
    private boolean macString2byte(String macString, byte[] bytes){
        String[] macStrings = macString.split(":");
        if (macStrings.length != 6){
            return false;
        }

        for (int i = 0; i < 6; i++) {
            try {
                Integer subMacIntegar =  Integer.valueOf(macStrings[i],16);
                bytes[i] = MessagePacket.intToByte(subMacIntegar.intValue());
            }
            catch (NumberFormatException e){
                Log.d("%s",e.getMessage());
                return false;
            }
        }
        return true;
    }
    private void handleRespAck(MessagePacket packet){
        if(packet.payload != null && packet.payload.length == 1){
            mAck.add(packet.payload[0] & 0xFF);
        }
    }

    private void handleCharacteristicData(final byte[] data){
        Log.d(TAG, "[RECV_DATA] 处理接收数据, 原始数据: " + HexUtils.formatHexString(data, ' '));
        MessagePacket packet = MessagePacket.parsePacket(data);
        if(packet == null)
        {
            Log.e(TAG, "[RECV_DATA] 数据包解析失败, 可能CRC校验错误");
            onError(BleWiFiBaseResult.STATUS_INVALID_PARAMS);
            return;
        }
        Log.d(TAG, String.format(Locale.ENGLISH,
                "[RECV_DATA] 解析结果: cmd=0x%02X seq=%d flag=0x%02X no=%d payloadLen=%d",
                packet.cmd & 0xFF, packet.seq & 0xFF, packet.flag & 0xFF,
                packet.no & 0xFF, packet.payload != null ? packet.payload.length : 0));
        if(packet.payload != null) {
            Log.d(TAG, "[RECV_DATA] payload数据: " + HexUtils.formatHexString(packet.payload, ' '));
        }
        if(mRecvSequence.getAndIncrement() != packet.seq){
            Log.w(TAG, "[RECV_DATA] 序列号不匹配! 期望=" + (mRecvSequence.get() - 1) + ", 实际=" + (packet.seq & 0xFF));
            return;
        }
        if(packet.cmd == MessagePacket.PACKET_RESP_CMD_ACK){
            Log.d(TAG, "[RECV_DATA] 收到ACK响应, seq=" + (packet.payload != null && packet.payload.length > 0 ? (packet.payload[0] & 0xFF) : "?"));
            handleRespAck(packet);
            return;
        }
        boolean isLastPacket = (packet.flag & MessagePacket.PACKET_FLAG_LAST_PACKET_MASK) == 0;
        boolean isEncrypted = (packet.flag & MessagePacket.PACKET_FLAG_ENCRYPT_MASK) != 0;
        Log.d(TAG, "[RECV_DATA] 标志位解析 - 最后一包: " + isLastPacket + ", 加密: " + isEncrypted);
        if(mRecvMessages == null){
            mRecvMessages = new MessageEncode();
        }
        mRecvMessages.addMessagePacket(packet);
        if(isLastPacket){
            Log.d(TAG, "[RECV_DATA] 收到最后一包, 开始解码...");
            BleWiFiBaseResult result = mRecvMessages.decode(mAesKey);
            mRecvMessages = null;
            if(result == null) {
                Log.e(TAG, "[RECV_DATA] 解码失败, result为null");
                return;
            }
            Log.d(TAG, "[RECV_DATA] 解码成功, status=" + result.getStatus());
            switch (packet.cmd & 0xFF){
                case MessagePacket.PACKET_RESP_CMD_CONFIG_STA:
                    BleWiFiConfigStaResult staResult = (BleWiFiConfigStaResult) result;
                    Log.d(TAG, "[RECV_DATA] CONFIG_STA响应: status=" + staResult.getStatus()
                            + ", MAC=" + staResult.getMac()
                            + ", IP=" + staResult.getIpAddress());
                    onConfigStaResult(staResult);
                    break;
                case MessagePacket.PACKET_RESP_CMD_KEY_EXCHANGE:
                    BleWiFiNegotiateSecretKeyResult keyResult = (BleWiFiNegotiateSecretKeyResult)result;
                    Log.d(TAG, "[RECV_DATA] KEY_EXCHANGE响应: 加密密钥长度="
                            + (keyResult.getEncryptedKey() != null ? keyResult.getEncryptedKey().length : 0));
                    if(keyResult.getEncryptedKey() != null) {
                        Log.d(TAG, "[RECV_DATA] 加密密钥数据: " + HexUtils.formatHexString(keyResult.getEncryptedKey(), ' '));
                    }
                    mAesKey = RSAUtils.decryptByRsaPrikey(mRsaKeyMap, keyResult.getEncryptedKey());
                    onDebugMessage(String.format("aeskey len %d", mAesKey != null ? mAesKey.length : 0));
                    if(mAesKey == null){
                        Log.e(TAG, "[RECV_DATA] RSA解密AES密钥失败");
                        onError(BleWiFiBaseResult.STATUS_NEGOTIATE_SECRET_KEY);
                        break;
                    }
                    Log.d(TAG, "[RECV_DATA] AES密钥协商成功, 长度=" + mAesKey.length);
                    Log.d(TAG, "[RECV_DATA] AES Key: " + HexUtils.formatHexString(mAesKey, ' '));
                    onDebugMessage("AesKey: "+HexUtils.formatHexString(mAesKey, ','));
                    mEncrypt = true;
                    onNegotiateSecretKeyResult(result);
                    break;
            }
        }
    }

//    private class GattCallback extends BluetoothGattCallback {
//        @Override
//        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
//
//        }
//
//    }
    private class InnerGattCallback extends BluetoothGattCallback {
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            String devAddr = gatt.getDevice().getAddress();
            String devName = gatt.getDevice().getName();
            Log.d(TAG, String.format(Locale.ENGLISH,
                    "[GATT] onConnectionStateChange 设备=%s(%s), status=%d, newState=%d",
                    devName, devAddr, status, newState));
            if (status == BluetoothGatt.GATT_SUCCESS) {
                if (newState == BluetoothProfile.STATE_CONNECTED)
                switch (newState) {
                    case BluetoothProfile.STATE_CONNECTED:
                        Log.d(TAG, String.format("[GATT] 蓝牙已连接 %s(%s)", devName, devAddr));
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
                        }
                        Log.d(TAG, "[GATT] 开始发现服务...");
                        gatt.discoverServices();
                        onConnected();
                        break;
                    case BluetoothProfile.STATE_DISCONNECTED:
                        Log.d(TAG, String.format("[GATT] 蓝牙已断开 %s(%s)", devName, devAddr));
                        gatt.close();
                        onDisconnected();
                        break;
                }
            }
            else {
                Log.w(TAG, String.format("[GATT] 连接状态变更失败 status=%d %s(%s)", status, devName, devAddr));
                gatt.close();
                onDisconnected();
            }
        }

        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            BluetoothGattService service = null;
            BluetoothGattCharacteristic writeChar = null;
            BluetoothGattCharacteristic notifyChar = null;
            Log.d(TAG, String.format(Locale.ENGLISH, "[GATT] onServicesDiscovered status=%d", status));

            // 打印所有发现的服务和特征值
            List<BluetoothGattService> services = gatt.getServices();
            Log.d(TAG, "[GATT] 发现 " + services.size() + " 个服务:");
            for (BluetoothGattService svc : services) {
                Log.d(TAG, "[GATT]   Service: " + svc.getUuid());
                for (BluetoothGattCharacteristic chr : svc.getCharacteristics()) {
                    int props = chr.getProperties();
                    StringBuilder propStr = new StringBuilder();
                    if((props & BluetoothGattCharacteristic.PROPERTY_READ) != 0) propStr.append("READ,");
                    if((props & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) propStr.append("WRITE,");
                    if((props & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) propStr.append("WRITE_NO_RSP,");
                    if((props & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) propStr.append("NOTIFY,");
                    if((props & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) propStr.append("INDICATE,");
                    Log.d(TAG, "[GATT]     Characteristic: " + chr.getUuid() + " [" + propStr + "]");
                }
            }

            if (status == BluetoothGatt.GATT_SUCCESS) {
                service = gatt.getService(ConfigInfo.UUID_SERVICE_WIFT);
                Log.d(TAG, "[GATT] 目标Service: " + ConfigInfo.UUID_SERVICE_WIFT
                        + (service != null ? " (已找到)" : " (未找到!)"));
                if (service != null) {
                    writeChar = service.getCharacteristic(ConfigInfo.UUID_CHARARCTERISTIC_WRITE);
                    Log.d(TAG, "[GATT] 目标Write Characteristic: " + ConfigInfo.UUID_CHARARCTERISTIC_WRITE
                            + (writeChar != null ? " (已找到)" : " (未找到!)"));
                    if(writeChar != null) {
                        int props = writeChar.getProperties();
                        Log.d(TAG, "[GATT] Write Char属性: " + String.format("0x%02X", props));
                    }
                    notifyChar = writeChar; //service.getCharacteristic(ConfigInfo.UUID_CHARARCTERISTIC_READ);
                    if (notifyChar != null) {
                        Log.d(TAG, "[GATT] Notify Characteristic已就绪, 开启通知...");
                        gatt.setCharacteristicNotification(notifyChar, true);

                        mWriteChar = writeChar;
                        mNotifyChar = notifyChar;
                        mSendSequence = new AtomicInteger(0);
                        mRecvSequence = new AtomicInteger(0);
                        mCharacterChanged = new AtomicInteger(0);
                        Log.d(TAG, "[GATT] 特征值设置完成, 准备通信");
                        onServicesCharsDiscovered();
                    }
                }
            }
            else {
                Log.e(TAG, "[GATT] 服务发现失败, status=" + status);
                gatt.disconnect();
            }
        }
        public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic, int status) {
            if (characteristic != mWriteChar) {
                return;
            }
            Log.d(TAG, "[GATT] onCharacteristicWrite uuid=" + characteristic.getUuid() + " status=" + status);
            onDebugMessage("recv onCharacteristicWrite");
            synchronized (mWriteLock) {
                mCharacterChanged.getAndIncrement();
                mWriteLock.notify();
            }
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic) {
            if (characteristic != mNotifyChar) {
                return;
            }
            byte[] data = characteristic.getValue();
            Log.d(TAG,"[GATT] onCharacteristicChanged uuid=" + characteristic.getUuid()
                    + " 数据长度=" + (data != null ? data.length : 0));
            Log.d(TAG,"[GATT] 接收数据: " + HexUtils.formatHexString(data, ' '));
            onDebugMessage("<<<: "+HexUtils.formatHexString(data, ','));
            handleCharacteristicData(data);
        }
    }

    private abstract class ThrowableRunnable implements Runnable {
        @Override
        public void run() {
            try {
                execute();
            } catch (Exception e) {
                e.printStackTrace();
                onError(e);
            }
        }

        abstract void execute();

        void onError(Exception e) {
        }
    }
}
