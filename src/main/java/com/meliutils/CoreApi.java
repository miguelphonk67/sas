package com.meliutils;

import java.lang.reflect.Method;

/** Comprueba por reflexion si el mod MeliCore esta cargado (sin depender de el al compilar). */
public class CoreApi {
    private static Method method;

    public static boolean ok() {
        try {
            if (method == null) {
                method = Class.forName("com.melicore.MeliCore").getMethod("isLoaded");
            }
            return (Boolean) method.invoke(null);
        } catch (Throwable t) {
            return false;
        }
    }
}
