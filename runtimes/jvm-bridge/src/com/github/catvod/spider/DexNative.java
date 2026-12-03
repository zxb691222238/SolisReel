package com.github.catvod.spider;

import java.io.File;
import java.lang.reflect.Method;

public class DexNative {
    private static volatile File activeJar;

    public static void bindJar(File jarFile) {
        if (jarFile != null && jarFile.isFile()) {
            activeJar = jarFile;
        }
    }

    private static String callString(String signature, Object... args) {
        File jar = activeJar;
        if (jar == null) {
            return "";
        }
        try {
            Class<?> unpacker = Class.forName("com.solisreel.bridge.UnidbgGuardUnpacker", true, DexNative.class.getClassLoader());
            Method m = unpacker.getMethod("callStaticStringJni", File.class, String.class, String.class, Object[].class);
            Object res = m.invoke(null, jar, "com/github/catvod/spider/DexNative", signature, args);
            return res == null ? "" : String.valueOf(res);
        } catch (Throwable t) {
            return "";
        }
    }

    public static String encrypt(String input) {
        return callString("encrypt(Ljava/lang/String;)Ljava/lang/String;", input == null ? "" : input);
    }

    public static String decrypt(String input) {
        return callString("decrypt(Ljava/lang/String;)Ljava/lang/String;", input == null ? "" : input);
    }

    public static String native_ting_md5(String input) {
        return callString("native_ting_md5(Ljava/lang/String;)Ljava/lang/String;", input == null ? "" : input);
    }

    public static String noxSign(String a, String b, String c) {
        return callString(
                "noxSign(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
                a == null ? "" : a,
                b == null ? "" : b,
                c == null ? "" : c
        );
    }

    public static int[] calcResult(int[] input) {
        File jar = activeJar;
        if (jar == null) {
            return new int[0];
        }
        try {
            Class<?> unpacker = Class.forName("com.solisreel.bridge.UnidbgGuardUnpacker", true, DexNative.class.getClassLoader());
            Method m = unpacker.getMethod("callStaticIntArrayJni", File.class, String.class, String.class, int[].class);
            Object res = m.invoke(null, jar, "com/github/catvod/spider/DexNative", "calcResult([I)[I", input);
            return res instanceof int[] ? (int[]) res : new int[0];
        } catch (Throwable t) {
            return new int[0];
        }
    }

    public static void danmuStart() {}
}
