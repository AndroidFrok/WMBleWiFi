package com.winnnermicro.blewifilibrary.utils;

import android.util.Log;

import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.HashMap;
import java.util.Map;

import javax.crypto.Cipher;

public class RSAUtils {

    private static final String TAG = "BleWiFiClient";
    public static final String KEY_ALGORITHM = "RSA";
    //public static final String SIGNATURE_ALGORITHM = "MD5withRSA";
    private static final String PUBLIC_KEY = "RSAPublicKey";
    private static final String PRIVATE_KEY = "RSAPrivateKey";

    /**
     * 获得公钥 - PKCS#1格式
     * 小程序使用JSEncrypt生成的密钥对，公钥格式为PKCS#1（BEGIN RSA PUBLIC KEY），
     * 提取方式为去除PEM头尾后Base64解码，得到的是PKCS#1 DER编码的公钥。
     * Java的RSAPublicKey.getEncoded()返回的是X.509 SubjectPublicKeyInfo格式，
     * 需要从中提取出PKCS#1格式的公钥才能与设备兼容。
     */
    public static byte[] getPublicKey(Map<String, Object> keyMap) throws Exception {
        RSAPublicKey publicKey = (RSAPublicKey) keyMap.get(PUBLIC_KEY);
        // Java返回X.509 SubjectPublicKeyInfo格式，需要提取内部的PKCS#1格式
        byte[] x509Encoded = publicKey.getEncoded();
        Log.d(TAG, "[RSA] X.509 SubjectPublicKeyInfo length: " + x509Encoded.length);
        Log.d(TAG, "[RSA] X.509 data: " + HexUtils.formatHexString(x509Encoded, ' '));

        // 使用BouncyCastle提取PKCS#1格式公钥
        // SubjectPublicKeyInfo结构: SEQUENCE { AlgorithmIdentifier, BIT STRING { RSAPublicKey } }
        // BIT STRING的第一个字节是unused bits count（RSA密钥为0），后面才是PKCS#1 RSAPublicKey
        org.bouncycastle.asn1.x509.SubjectPublicKeyInfo spki =
                org.bouncycastle.asn1.x509.SubjectPublicKeyInfo.getInstance(x509Encoded);
        byte[] rawKeyBytes = spki.getPublicKeyData().getBytes();

        // 跳过第一个字节（BIT STRING的unused bits count，对RSA密钥始终为0）
        byte[] pkcs1Key = new byte[rawKeyBytes.length - 1];
        System.arraycopy(rawKeyBytes, 1, pkcs1Key, 0, pkcs1Key.length);

        Log.d(TAG, "[RSA] PKCS#1 RSAPublicKey length: " + pkcs1Key.length);
        Log.d(TAG, "[RSA] PKCS#1 data: " + HexUtils.formatHexString(pkcs1Key, ' '));
        return pkcs1Key;
    }

    //获得私钥
    public static byte[] getPrivateKey(Map<String, Object> keyMap) throws Exception {
        //获得map中的私钥对象 转为key对象
        Key key = (Key) keyMap.get(PRIVATE_KEY);
        //byte[] privateKey = key.getEncoded();
        //编码返回字符串
        return (key.getEncoded());
    }

    //map对象中存放公私钥
    public static Map<String, Object> initKey() throws Exception {
        //获得对象 KeyPairGenerator 参数 RSA 1024个字节
        KeyPairGenerator keyPairGen = KeyPairGenerator.getInstance(KEY_ALGORITHM);
        keyPairGen.initialize(1024);
        //通过对象 KeyPairGenerator 获取对象KeyPair
        KeyPair keyPair = keyPairGen.generateKeyPair();

        //通过对象 KeyPair 获取RSA公私钥对象RSAPublicKey RSAPrivateKey
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) keyPair.getPrivate();
        //公私钥对象存入map中
        Map<String, Object> keyMap = new HashMap<String, Object>(2);
        keyMap.put(PUBLIC_KEY, publicKey);
        keyMap.put(PRIVATE_KEY, privateKey);
        return keyMap;
    }

    public static byte[] decryptByRsaPrikey(Map<String, Object> keyMap, byte[] cipherText) {
        try {
            AESUtils.initialize();
            Log.d(TAG, "[RSA] 开始RSA解密");
            Log.d(TAG, "[RSA] 加密数据长度: " + (cipherText != null ? cipherText.length : 0));
            if (cipherText != null && cipherText.length > 0) {
                Log.d(TAG, "[RSA] 加密数据: " + HexUtils.formatHexString(cipherText, ' '));
            }

            Object keyObj = keyMap.get(PRIVATE_KEY);
            if (keyObj == null) {
                Log.e(TAG, "[RSA] 错误: 私钥对象为null");
                return null;
            }
            Log.d(TAG, "[RSA] 私钥类型: " + keyObj.getClass().getName());

            if (!(keyObj instanceof RSAPrivateKey)) {
                Log.e(TAG, "[RSA] 错误: 密钥不是RSAPrivateKey类型");
                return null;
            }

            RSAPrivateKey privateKey = (RSAPrivateKey) keyObj;
            Log.d(TAG, "[RSA] RSA私钥模数长度: " + (privateKey.getModulus() != null ? privateKey.getModulus().bitLength() : 0) + " 位");

            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding", "BC");
            cipher.init(Cipher.DECRYPT_MODE, privateKey);

            int expectedBlockSize = (privateKey.getModulus().bitLength() / 8);
            Log.d(TAG, "[RSA] 期望RSA解密块大小: " + expectedBlockSize + " 字节");

            if (cipherText == null || cipherText.length == 0) {
                Log.e(TAG, "[RSA] 错误: 加密数据为空");
                return null;
            }

            if (cipherText.length != expectedBlockSize) {
                Log.w(TAG, "[RSA] 警告: 加密数据长度(" + cipherText.length + ")与期望块大小(" + expectedBlockSize + ")不匹配");
            }

            byte[] plainText = cipher.doFinal(cipherText);
            Log.d(TAG, "[RSA] 解密成功, AES密钥长度: " + (plainText != null ? plainText.length : 0));
            if (plainText != null && plainText.length > 0) {
                Log.d(TAG, "[RSA] AES密钥数据: " + HexUtils.formatHexString(plainText, ' '));
            }
            return plainText;
        }
        catch (Exception ex)
        {
            Log.e(TAG, "[RSA] RSA解密异常: " + ex.getMessage());
            ex.printStackTrace();
            return null;
        }
    }
    public static byte[] encryptByPubkey( Map<String, Object> keyMap, byte[] cipherText ) {
        try {
            AESUtils.initialize();
            Log.d(TAG, "[RSA] 开始RSA加密");
            Log.d(TAG, "[RSA] 原始数据长度: " + (cipherText != null ? cipherText.length : 0));
            if (cipherText != null && cipherText.length > 0) {
                Log.d(TAG, "[RSA] 原始数据: " + HexUtils.formatHexString(cipherText, ' '));
            }

            Object keyObj = keyMap.get(PUBLIC_KEY);
            if (keyObj == null) {
                Log.e(TAG, "[RSA] 错误: 公钥对象为null");
                return null;
            }

            if (!(keyObj instanceof RSAPublicKey)) {
                Log.e(TAG, "[RSA] 错误: 密钥不是RSAPublicKey类型");
                return null;
            }

            RSAPublicKey publicKey = (RSAPublicKey) keyObj;
            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding", "BC");
            cipher.init(Cipher.ENCRYPT_MODE, publicKey);
            byte[] outStr = cipher.doFinal(cipherText);
            Log.d(TAG, "[RSA] 加密成功, 加密后长度: " + (outStr != null ? outStr.length : 0));
            return outStr;
        } catch (Exception ex) {
            Log.e(TAG, "[RSA] RSA加密异常: " + ex.getMessage());
            ex.printStackTrace();
            return null;
        }
    }
}
