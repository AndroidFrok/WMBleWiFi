package com.winnnermicro.blewifilibrary;

import android.content.pm.PackageManager;
import android.util.Log;

import com.winnnermicro.blewifilibrary.data.PackManager;
import com.winnnermicro.blewifilibrary.utils.HexUtils;
import com.winnnermicro.blewifilibrary.utils.RSAUtils;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.*;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
public class ExampleUnitTest {
    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }

    @Test
    public void rsa_test(){
        try {
            Map<String, Object> keyMap = RSAUtils.initKey();
            String strPubkey = HexUtils.formatHexString(RSAUtils.getPublicKey(keyMap), ' ');
            byte aesKeyData[] = {(byte)0xa3, (byte)0xa4, (byte)0xce, 0x09, 0x21, 0x38, 0x6e, (byte)0x95, (byte)0x98, (byte)0xbd,
                    (byte)0x8a, (byte)0xec,(byte)0xdf, (byte)0xb0, 0x62, (byte)0x88};
            byte[] encryptedKey = RSAUtils.encryptByPubkey(keyMap, aesKeyData);
            System.out.println("encryptedKey: "+HexUtils.formatHexString(encryptedKey, ' '));
            byte[] plainKey = RSAUtils.decryptByRsaPrikey(keyMap, encryptedKey);
            System.out.println("plainKey: "+HexUtils.formatHexString(plainKey, ' '));
        }
        catch (Exception e){
            e.printStackTrace();
        }
    }

    @Test
    public void crc8_test(){
//        byte data[] = {(byte)0x8A, 0, 0, 0, (byte)0x81, 1, 0, 0x2B};
        byte data[] = {(byte)0x8A, 1, 0, 1, 0x11, 0x75};
        PackManager pm = new PackManager();
        byte aa = pm.calCRC8(data, data.length - 1, 0);
        assertEquals(aa, data[data.length - 1]);
    }
}