package oca.comun;

import java.io.Closeable;
import java.io.IOException;

public class UtilidadesIO {

    public static void cerrar(Closeable o) {
        try {
            if (o != null) {
                o.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}