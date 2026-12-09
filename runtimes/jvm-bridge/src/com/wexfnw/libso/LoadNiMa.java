package com.wexfnw.libso;

import android.content.Context;
import com.solisreel.bridge.UnidbgGuardUnpacker;

import java.io.File;
import java.util.Random;

/**
 * 宿主桥接版 com.wexfnw.libso.LoadNiMa：
 * 通过父委托机制优先于爬虫 DEX 中的同名类加载，将原生 libwex_v8.so / libwex_v7.so 调用
 * 路由到 UnidbgGuardUnpacker，避免桌面端 System.load 安卓 ARM .so 触发 NoClassDefFoundError。
 */
public class LoadNiMa {
    private static volatile File activeJar;
    private static volatile File activeAssetsDir;
    private static final char[] RAND_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789".toCharArray();

    public static void bind(File jarFile, File assetsDir) {
        if (jarFile != null && jarFile.isFile()) {
            activeJar = jarFile;
        }
        if (assetsDir != null) {
            activeAssetsDir = assetsDir;
        }
    }

    public static void init() {
    }

    public static void init(String input) {
        File jar = activeJar;
        if (jar == null) {
            return;
        }
        try {
            UnidbgGuardUnpacker.callAuxStaticVoidJni(
                    jar,
                    activeAssetsDir,
                    "libwex",
                    "com/wexfnw/libso/LoadNiMa",
                    "init(Ljava/lang/String;)V",
                    input == null ? "" : input
            );
        } catch (Throwable ignored) {
        }
    }

    public static boolean contains(String input) {
        File jar = activeJar;
        if (jar == null) {
            return false;
        }
        try {
            return UnidbgGuardUnpacker.callAuxStaticBooleanJni(
                    jar,
                    activeAssetsDir,
                    "libwex",
                    "com/wexfnw/libso/LoadNiMa",
                    "contains(Ljava/lang/String;)Z",
                    input == null ? "" : input
            );
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String decode(Context ctx, String input) {
        File jar = activeJar;
        if (jar == null) {
            return "";
        }
        try {
            return UnidbgGuardUnpacker.callAuxStaticStringJni(
                    jar,
                    activeAssetsDir,
                    "libwex",
                    "com/wexfnw/libso/LoadNiMa",
                    "decode(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
                    ctx,
                    input == null ? "" : input
            );
        } catch (Throwable t) {
            throw new RuntimeException("LoadNiMa.decode Unidbg call failed: " + t.getMessage(), t);
        }
    }

    public static String decodedata(Context ctx, String input) {
        File jar = activeJar;
        if (jar == null) {
            return "";
        }
        try {
            return UnidbgGuardUnpacker.callAuxStaticStringJni(
                    jar,
                    activeAssetsDir,
                    "libwex",
                    "com/wexfnw/libso/LoadNiMa",
                    "decodedata(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
                    ctx,
                    input == null ? "" : input
            );
        } catch (Throwable t) {
            throw new RuntimeException("LoadNiMa.decodedata Unidbg call failed: " + t.getMessage(), t);
        }
    }

    public static int deleteFilesWithFeature(String dir, String feature) {
        return 0;
    }

    public static String generateRandomString(int len) {
        if (len <= 0) {
            return "";
        }
        Random r = new Random();
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(RAND_CHARS[r.nextInt(RAND_CHARS.length)]);
        }
        return sb.toString();
    }
}
