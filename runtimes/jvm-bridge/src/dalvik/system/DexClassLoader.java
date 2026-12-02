package dalvik.system;

import java.net.URL;
import java.net.URLClassLoader;

public class DexClassLoader extends URLClassLoader {
    public DexClassLoader(String dexPath, String optimizedDirectory, String librarySearchPath, ClassLoader parent) {
        super(new URL[0], parent);
    }
}
