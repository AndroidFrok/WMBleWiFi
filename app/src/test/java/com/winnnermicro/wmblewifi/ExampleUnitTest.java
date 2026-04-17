package com.winnnermicro.wmblewifi;

import android.util.Log;

import com.winnnermicro.blewifilibrary.utils.AESUtils;
import com.winnnermicro.blewifilibrary.utils.HexUtils;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
public class ExampleUnitTest {
    private static final String TAG = "ExampleUnitTest";
    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }

    @Test
    public void TestAes(){
        byte contentData[] = {0x01, 0x0c, 0x54, 0x50, 0x2d, 0x4c, 0x49, 0x4e, 0x4b, 0x5f, 0x38, 0x32, 0x30, 0x30, 0x02, 0x07};
        byte aesKeyData[] = {(byte)0xa3, (byte)0xa4, (byte)0xce, 0x09, 0x21, 0x38, 0x6e, (byte)0x95, (byte)0x98, (byte)0xbd,
                (byte)0x8a, (byte)0xec,(byte)0xdf, (byte)0xb0, 0x62, (byte)0x88};
        byte[] encrypted = AESUtils.Encrypt(contentData, aesKeyData);
        System.out.println(HexUtils.formatHexString(encrypted, ' '));
        byte[] decrypted = AESUtils.Decrypt(encrypted, aesKeyData);
        System.out.println(HexUtils.formatHexString(decrypted, ' '));
    }
}