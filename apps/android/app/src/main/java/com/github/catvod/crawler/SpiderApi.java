package com.github.catvod.crawler;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class SpiderApi {

    public static Class<?> loadClass(String className) {
        if (className == null || className.isEmpty()) {
            return null;
        }
        try {
            return Class.forName(className);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return null;
        }
    }

    public static Object newInstance(String className, Class<?>[] paramTypes, Object... args) {
        Class<?> clazz = loadClass(className);
        if (clazz == null) {
            return null;
        }
        try {
            if (paramTypes == null || paramTypes.length == 0) {
                return clazz.getDeclaredConstructor().newInstance();
            }
            Constructor<?> constructor = clazz.getDeclaredConstructor(paramTypes);
            constructor.setAccessible(true);
            return constructor.newInstance(args);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return null;
        }
    }

    public static Object invoke(Object target, String methodName, Class<?>[] paramTypes, Object... args) {
        if (target == null || methodName == null) {
            return null;
        }
        try {
            Method method = findMethod(target.getClass(), methodName, paramTypes);
            if (method == null) {
                return null;
            }
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return null;
        }
    }

    public static Object invokeStatic(Class<?> clazz, String methodName, Class<?>[] paramTypes, Object... args) {
        if (clazz == null || methodName == null) {
            return null;
        }
        try {
            Method method = findMethod(clazz, methodName, paramTypes);
            if (method == null) {
                return null;
            }
            method.setAccessible(true);
            return method.invoke(null, args);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return null;
        }
    }

    public static Object getField(Object target, String fieldName) {
        if (target == null || fieldName == null) {
            return null;
        }
        try {
            Field field = findField(target.getClass(), fieldName);
            if (field == null) {
                return null;
            }
            field.setAccessible(true);
            return field.get(target);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return null;
        }
    }

    public static boolean setField(Object target, String fieldName, Object value) {
        if (target == null || fieldName == null) {
            return false;
        }
        try {
            Field field = findField(target.getClass(), fieldName);
            if (field == null) {
                return false;
            }
            field.setAccessible(true);
            field.set(target, value);
            return true;
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return false;
        }
    }

    public static Object getStaticField(Class<?> clazz, String fieldName) {
        if (clazz == null || fieldName == null) {
            return null;
        }
        try {
            Field field = findField(clazz, fieldName);
            if (field == null) {
                return null;
            }
            field.setAccessible(true);
            return field.get(null);
        } catch (Throwable e) {
            SpiderDebug.log(e);
            return null;
        }
    }

    public static boolean hasMethod(Object target, String methodName, Class<?>... paramTypes) {
        if (target == null || methodName == null) {
            return false;
        }
        return findMethod(target.getClass(), methodName, paramTypes) != null;
    }

    private static Method findMethod(Class<?> clazz, String methodName, Class<?>[] paramTypes) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredMethod(methodName, paramTypes);
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    private static Field findField(Class<?> clazz, String fieldName) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
