package com.solisreel.bridge;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Fixes a known dex2jar v2.4 codegen bug where fill-array-data hex decoding emits:
 *   aload_dest; iconst_0; ldc hex; invokestatic $d2j$hex$...$decode_*; iconst_0; push len; invokestatic System.arraycopy
 * with src and dest swapped (copying zeros from dest into the newly decoded array and discarding it).
 */
public final class D2jFix {
    private static final String HELPER_INTERNAL_NAME = "com/solisreel/bridge/D2jFix";

    public static void arraycopy(Object dest, int destPos, Object src, int srcPos, int length) {
        System.arraycopy(src, srcPos, dest, destPos, length);
    }

    public static int patchJar(File jarFile) throws IOException {
        if (jarFile == null || !jarFile.isFile()) {
            return 0;
        }
        File tmpFile = new File(jarFile.getParentFile(), jarFile.getName() + ".d2jfix.tmp");
        int patchedCount = 0;
        try (ZipFile inZip = new ZipFile(jarFile);
             ZipOutputStream outZip = new ZipOutputStream(new FileOutputStream(tmpFile))) {
            Enumeration<? extends ZipEntry> entries = inZip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                ZipEntry outEntry = new ZipEntry(entry.getName());
                outZip.putNextEntry(outEntry);
                if (!entry.isDirectory()) {
                    byte[] bytes;
                    try (InputStream is = inZip.getInputStream(entry)) {
                        bytes = is.readAllBytes();
                    }
                    if (entry.getName().endsWith(".class") && containsAscii(bytes, "$d2j$hex$")) {
                        byte[] patched = patchClassBytes(bytes);
                        if (patched != null) {
                            bytes = patched;
                            patchedCount++;
                        }
                    }
                    outZip.write(bytes);
                }
                outZip.closeEntry();
            }
        }
        if (patchedCount > 0) {
            Files.move(tmpFile.toPath(), jarFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } else {
            tmpFile.delete();
        }
        return patchedCount;
    }

    private static boolean containsAscii(byte[] data, String needle) {
        byte[] n = needle.getBytes(StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i <= data.length - n.length; i++) {
            for (int j = 0; j < n.length; j++) {
                if (data[i + j] != n[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static byte[] patchClassBytes(byte[] b) {
        if (b.length < 16 || u4(b, 0) != 0xCAFEBABE) {
            return null;
        }
        int pos = 8;
        int cpCount = u2(b, pos);
        pos += 2;
        if (cpCount + 3 > 65535) {
            return null;
        }

        String[] utf8 = new String[cpCount];
        int[] classNameIdx = new int[cpCount];
        int[] natNameIdx = new int[cpCount];
        int[] natDescIdx = new int[cpCount];
        int[] mrefClassIdx = new int[cpCount];
        int[] mrefNatIdx = new int[cpCount];

        for (int i = 1; i < cpCount; i++) {
            int tag = b[pos++] & 0xFF;
            switch (tag) {
                case 1: { // Utf8
                    int len = u2(b, pos);
                    pos += 2;
                    utf8[i] = new String(b, pos, len, StandardCharsets.UTF_8);
                    pos += len;
                    break;
                }
                case 3: // Integer
                case 4: // Float
                case 9: // Fieldref
                case 11: // InterfaceMethodref
                case 17: // Dynamic
                case 18: // InvokeDynamic
                    pos += 4;
                    break;
                case 5: // Long
                case 6: // Double
                    pos += 8;
                    i++;
                    break;
                case 7: // Class
                    classNameIdx[i] = u2(b, pos);
                    pos += 2;
                    break;
                case 8: // String
                case 16: // MethodType
                case 19: // Module
                case 20: // Package
                    pos += 2;
                    break;
                case 10: // Methodref
                    mrefClassIdx[i] = u2(b, pos);
                    mrefNatIdx[i] = u2(b, pos + 2);
                    pos += 4;
                    break;
                case 12: // NameAndType
                    natNameIdx[i] = u2(b, pos);
                    natDescIdx[i] = u2(b, pos + 2);
                    pos += 4;
                    break;
                case 15: // MethodHandle
                    pos += 3;
                    break;
                default:
                    return null;
            }
        }
        int cpEndPos = pos;

        int sysArraycopyIdx = -1;
        int sysArraycopyNatIdx = -1;
        Set<Integer> decodeMethodIndices = new HashSet<>();

        for (int i = 1; i < cpCount; i++) {
            if (mrefClassIdx[i] != 0 && mrefNatIdx[i] != 0) {
                String cls = utf8[classNameIdx[mrefClassIdx[i]]];
                String mName = utf8[natNameIdx[mrefNatIdx[i]]];
                String mDesc = utf8[natDescIdx[mrefNatIdx[i]]];
                if ("java/lang/System".equals(cls)
                        && "arraycopy".equals(mName)
                        && "(Ljava/lang/Object;ILjava/lang/Object;II)V".equals(mDesc)) {
                    sysArraycopyIdx = i;
                    sysArraycopyNatIdx = mrefNatIdx[i];
                } else if (mName != null && mName.startsWith("$d2j$hex$")) {
                    decodeMethodIndices.add(i);
                }
            }
        }

        if (sysArraycopyIdx < 0 || decodeMethodIndices.isEmpty()) {
            return null;
        }

        int newUtf8Idx = cpCount;
        int newClassIdx = cpCount + 1;
        int newMethodrefIdx = cpCount + 2;

        // Copy tail (everything after constant pool) so we can patch Code attributes in place
        byte[] tail = new byte[b.length - cpEndPos];
        System.arraycopy(b, cpEndPos, tail, 0, tail.length);

        int t = 6; // access_flags, this_class, super_class
        int ifaceCount = u2(tail, t);
        t += 2 + ifaceCount * 2;
        int fieldCount = u2(tail, t);
        t += 2;
        for (int f = 0; f < fieldCount; f++) {
            t += 6;
            int ac = u2(tail, t);
            t += 2;
            for (int a = 0; a < ac; a++) {
                t += 2;
                int al = u4(tail, t);
                t += 4 + al;
            }
        }
        int methodCount = u2(tail, t);
        t += 2;
        boolean modified = false;
        for (int m = 0; m < methodCount; m++) {
            t += 6;
            int ac = u2(tail, t);
            t += 2;
            for (int a = 0; a < ac; a++) {
                int attrNameIdx = u2(tail, t);
                t += 2;
                int attrLen = u4(tail, t);
                t += 4;
                if (attrNameIdx < cpCount && "Code".equals(utf8[attrNameIdx]) && attrLen >= 12) {
                    int codeLen = u4(tail, t + 4);
                    int codeStart = t + 8;
                    int codeEnd = codeStart + codeLen;
                    if (patchCodeSegment(tail, codeStart, codeEnd, decodeMethodIndices, sysArraycopyIdx, newMethodrefIdx)) {
                        modified = true;
                    }
                }
                t += attrLen;
            }
        }

        if (!modified) {
            return null;
        }

        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(b.length + 64);
            DataOutputStream dos = new DataOutputStream(baos);
            dos.write(b, 0, 8);
            dos.writeShort(cpCount + 3);
            dos.write(b, 10, cpEndPos - 10);
            // 1) CONSTANT_Utf8
            byte[] helperBytes = HELPER_INTERNAL_NAME.getBytes(StandardCharsets.UTF_8);
            dos.writeByte(1);
            dos.writeShort(helperBytes.length);
            dos.write(helperBytes);
            // 2) CONSTANT_Class
            dos.writeByte(7);
            dos.writeShort(newUtf8Idx);
            // 3) CONSTANT_Methodref
            dos.writeByte(10);
            dos.writeShort(newClassIdx);
            dos.writeShort(sysArraycopyNatIdx);
            // Tail
            dos.write(tail);
            dos.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private static boolean patchCodeSegment(
            byte[] buf,
            int start,
            int end,
            Set<Integer> decodeMethodIndices,
            int sysArraycopyIdx,
            int newMethodrefIdx
    ) {
        boolean patched = false;
        for (int i = start; i + 2 < end; i++) {
            if ((buf[i] & 0xFF) == 0xB8) { // invokestatic
                int idx = u2(buf, i + 1);
                if (decodeMethodIndices.contains(idx)) {
                    // Expect: iconst_0 (0x03), push int len, invokestatic System.arraycopy (0xB8 sysArraycopyIdx)
                    int p = i + 3;
                    if (p < end && (buf[p] & 0xFF) == 0x03) {
                        p++;
                        int op = p < end ? (buf[p] & 0xFF) : -1;
                        if (op >= 0x02 && op <= 0x08) { // iconst_m1..iconst_5
                            p += 1;
                        } else if (op == 0x10 || op == 0x12) { // bipush / ldc
                            p += 2;
                        } else if (op == 0x11 || op == 0x13) { // sipush / ldc_w
                            p += 3;
                        } else {
                            continue;
                        }
                        if (p + 2 < end && (buf[p] & 0xFF) == 0xB8 && u2(buf, p + 1) == sysArraycopyIdx) {
                            buf[p + 1] = (byte) ((newMethodrefIdx >>> 8) & 0xFF);
                            buf[p + 2] = (byte) (newMethodrefIdx & 0xFF);
                            patched = true;
                            i = p + 2;
                        }
                    }
                }
            }
        }
        return patched;
    }

    private static int u2(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static int u4(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24)
                | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8)
                | (b[off + 3] & 0xFF);
    }
}
