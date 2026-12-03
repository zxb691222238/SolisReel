package android.content.pm;

public class Signature {
    private final byte[] bytes;

    public Signature(byte[] signature) {
        this.bytes = signature == null ? new byte[0] : signature;
    }

    public byte[] toByteArray() {
        return bytes;
    }
}
