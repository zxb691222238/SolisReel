package com.github.catvod.spider;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class MyCrypto {

    public static final int o00o00o00o0oo0000o0 = 0;

    private MyCrypto() {
    }
    public static byte[] md5(byte[] data) {
        return digest("MD5", data);
    }

    public static byte[] sha1(byte[] data) {
        return digest("SHA-1", data);
    }

    public static byte[] sha256(byte[] data) {
        return digest("SHA-256", data);
    }

    public static byte[] hmacSha1(byte[] key, byte[] data) {
        return hmac("HmacSHA1", key, data);
    }

    public static byte[] hmacSha256(byte[] key, byte[] data) {
        return hmac("HmacSHA256", key, data);
    }

    public static byte[] aesEcbDecrypt(byte[] data, byte[] key) {
        return aes("AES/ECB/PKCS5Padding", Cipher.DECRYPT_MODE, data, key, null);
    }

    public static byte[] aesEcbEncrypt(byte[] data, byte[] key) {
        return aes("AES/ECB/PKCS5Padding", Cipher.ENCRYPT_MODE, data, key, null);
    }

    public static byte[] aesCbcDecrypt(byte[] data, byte[] key, byte[] iv) {
        return aes("AES/CBC/PKCS5Padding", Cipher.DECRYPT_MODE, data, key, iv);
    }

    public static byte[] aesCbcEncrypt(byte[] data, byte[] key, byte[] iv) {
        return aes("AES/CBC/PKCS5Padding", Cipher.ENCRYPT_MODE, data, key, iv);
    }

    public static byte[] get(byte[] a) {
        return new byte[0];
    }

    public static byte[] MyXo(byte[] a) {
        throw unsupported("MyXo");
    }

    public static byte[] TSaowu(byte[] a, String b) {
        throw unsupported("TSaowu");
    }

    public static byte[] awSign(byte[] a, String b) {
        throw unsupported("awSign");
    }

    public static byte[] czlc(byte[] a) {
        throw unsupported("czlc");
    }

    public static byte[] extDe(String a) {
        throw unsupported("extDe");
    }

    public static byte[] fsDec(byte[] a, String b, String c) {
        throw unsupported("fsDec");
    }

    public static byte[] huyaWs(byte[] a, String b) {
        throw unsupported("huyaWs");
    }

    public static byte[] huyaWup(byte[] a, String b) {
        throw unsupported("huyaWup");
    }

    public static byte[] hxqSign(int a, byte[] b, String c) {
        throw unsupported("hxqSign");
    }

    public static byte[] ngrSign(String a, byte[] b, String c) {
        throw unsupported("ngrSign");
    }

    public static byte[] v7d(byte[] a, byte[] b, String c, String d, String e) {
        throw unsupported("v7d");
    }

    public static byte[] v7e(byte[] a, byte[] b, byte[] c, String d) {
        throw unsupported("v7e");
    }

    public static void rungo(String a, String b, String c) {
        throw unsupported("rungo");
    }

    public static void o00o00o00o0o0000o0(String a, String b) {
        throw unsupported("o00o00o00o0o0000o0");
    }

    private static byte[] digest(String algorithm, byte[] data) {
        try {
            return MessageDigest.getInstance(algorithm).digest(safeBytes(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Digest failed: " + algorithm, e);
        }
    }

    private static byte[] hmac(String algorithm, byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(safeBytes(key), algorithm));
            return mac.doFinal(safeBytes(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC failed: " + algorithm, e);
        }
    }

    private static byte[] aes(String transformation, int mode, byte[] data, byte[] key, byte[] iv) {
        try {
            Cipher cipher = Cipher.getInstance(transformation);
            SecretKeySpec keySpec = new SecretKeySpec(safeBytes(key), "AES");
            if (iv != null) {
                cipher.init(mode, keySpec, new IvParameterSpec(iv));
            } else if (transformation.contains("/CBC/")) {
                cipher.init(mode, keySpec, new IvParameterSpec(new byte[16]));
            } else {
                cipher.init(mode, keySpec);
            }
            return cipher.doFinal(safeBytes(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES failed: " + transformation, e);
        }
    }

    private static byte[] safeBytes(byte[] data) {
        return data == null ? new byte[0] : data;
    }

    private static UnsupportedOperationException unsupported(String method) {
        return new UnsupportedOperationException("MyCrypto." + method + " 依赖嗷呜壳原生库，当前纯 Java 垫片不支持该方法");
    }
}
