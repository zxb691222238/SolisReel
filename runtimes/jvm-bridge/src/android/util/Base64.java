package android.util;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class Base64 {
    public static final int DEFAULT = 0;
    public static final int NO_PADDING = 1;
    public static final int NO_WRAP = 2;
    public static final int CRLF = 4;
    public static final int URL_SAFE = 8;
    public static final int NO_CLOSE = 16;

    public static String encodeToString(byte[] input, int flags) {
        return getEncoder(flags).encodeToString(input);
    }

    public static String encodeToString(byte[] input, int offset, int len, int flags) {
        byte[] slice = Arrays.copyOfRange(input, offset, offset + len);
        return getEncoder(flags).encodeToString(slice);
    }

    public static byte[] encode(byte[] input, int flags) {
        return getEncoder(flags).encode(input);
    }

    public static byte[] decode(String str, int flags) {
        return getDecoder(flags).decode(str);
    }

    public static byte[] decode(byte[] input, int flags) {
        return getDecoder(flags).decode(input);
    }

    public static byte[] decode(byte[] input, int offset, int len, int flags) {
        byte[] slice = Arrays.copyOfRange(input, offset, offset + len);
        return getDecoder(flags).decode(slice);
    }

    private static java.util.Base64.Encoder getEncoder(int flags) {
        java.util.Base64.Encoder encoder;
        if ((flags & URL_SAFE) != 0) {
            encoder = java.util.Base64.getUrlEncoder();
        } else if ((flags & NO_WRAP) != 0) {
            encoder = java.util.Base64.getEncoder();
        } else {
            byte[] lineSep = ((flags & CRLF) != 0)
                    ? new byte[]{'\r', '\n'}
                    : new byte[]{'\n'};
            encoder = java.util.Base64.getMimeEncoder(76, lineSep);
        }
        if ((flags & NO_PADDING) != 0) {
            encoder = encoder.withoutPadding();
        }
        return encoder;
    }

    private static java.util.Base64.Decoder getDecoder(int flags) {
        if ((flags & URL_SAFE) != 0) {
            return java.util.Base64.getUrlDecoder();
        }
        return java.util.Base64.getMimeDecoder();
    }
}
