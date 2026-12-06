package local.cerebro;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Busca Cerebro en la Wi-Fi: prueba el puerto 8765 de cada equipo de la red local
 * (las /24 de las interfaces del móvil) y se queda con los que responden a /api/estado.
 */
final class Buscador {
    static final int PUERTO = 8765;

    private Buscador() { }

    /** Prefijos "192.168.1." de las redes privadas a las que está conectado el móvil. */
    static List<String> redes() {
        Set<String> prefijos = new LinkedHashSet<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress a = ia.getAddress();
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    String ip = a.getHostAddress();
                    prefijos.add(ip.substring(0, ip.lastIndexOf('.') + 1));
                }
            }
        } catch (Exception ignorado) { }
        return new ArrayList<>(prefijos);
    }

    /** ¿Responde Cerebro en esta dirección (http://ip:puerto)? */
    static boolean responde(String base, int esperaMs) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(base + "/api/estado").openConnection();
            c.setConnectTimeout(esperaMs);
            c.setReadTimeout(esperaMs * 3);
            if (c.getResponseCode() != 200) return false;
            byte[] b = new byte[512];
            int n;
            try (InputStream in = c.getInputStream()) { n = in.read(b); }
            String s = n > 0 ? new String(b, 0, n, "UTF-8") : "";
            return s.contains("\"version\"") && s.contains("\"modo\"");
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Recorre las redes locales (unos segundos) y devuelve las direcciones donde está Cerebro. */
    static List<String> buscar() {
        List<String> hallados = Collections.synchronizedList(new ArrayList<>());
        ExecutorService hilos = Executors.newFixedThreadPool(48);
        for (String prefijo : redes()) {
            for (int i = 1; i < 255; i++) {
                final String base = "http://" + prefijo + i + ":" + PUERTO;
                hilos.execute(() -> { if (responde(base, 600)) hallados.add(base); });
            }
        }
        hilos.shutdown();
        try { hilos.awaitTermination(30, TimeUnit.SECONDS); } catch (InterruptedException ignorado) { }
        hilos.shutdownNow();
        Collections.sort(hallados);
        return hallados;
    }
}
