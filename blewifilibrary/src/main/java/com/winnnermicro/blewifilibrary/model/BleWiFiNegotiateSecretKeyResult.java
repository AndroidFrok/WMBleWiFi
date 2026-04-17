package com.winnnermicro.blewifilibrary.model;

import android.util.Log;
import android.util.SparseArray;

import com.winnnermicro.blewifilibrary.data.MessagePacket;

public class BleWiFiNegotiateSecretKeyResult extends BleWiFiBaseResult {

    private static final String TAG = "BleWiFiClient";
    private byte[] encryptedKey;
    public byte[] getEncryptedKey() {
        return encryptedKey;
    }

    public void setEncryptedKey(byte[] encryptedKey) {
        this.encryptedKey = encryptedKey;
    }

    public BleWiFiNegotiateSecretKeyResult(SparseArray<byte[]> objects) {
        super(objects);
        byte[] typePayload = objects.get(MessagePacket.PACKET_RESP_TLV_TYPE_PUB_ENC_KEY);
        if(typePayload != null){
            Log.d(TAG, "[KEY_RESULT] 找到0x87加密密钥, 长度=" + typePayload.length);
            setEncryptedKey(typePayload);
        } else {
            Log.w(TAG, "[KEY_RESULT] 未找到0x87加密密钥, mObjects中所有key: " + getAllKeys(objects));
        }
    }

    private String getAllKeys(SparseArray<byte[]> objects) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < objects.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(String.format("0x%02X", objects.keyAt(i)));
        }
        return sb.toString();
    }
}
