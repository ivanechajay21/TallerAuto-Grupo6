package com.sigtm.backend.security;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Obtiene la IP del cliente para los controles de límite de intentos.
 *
 * <p>Cuando la petición llega a través del proxy inverso (Nginx), la conexión directa
 * proviene de una dirección privada o de loopback. En ese caso se prioriza
 * {@code X-Real-IP}, que Nginx sobrescribe con la IP real, y después el último valor
 * de {@code X-Forwarded-For}, que es el añadido por el proxy más cercano. Si la
 * conexión directa no proviene de una red privada, las cabeceras se ignoran para
 * que un cliente no pueda falsificar su IP.</p>
 *
 * <p><strong>Importante:</strong> el backend debe ejecutarse detrás de un proxy
 * controlado y no exponerse directamente a Internet. Si se publica el puerto del
 * backend, un cliente podría enviar sus propias cabeceras de proxy.</p>
 */
public final class ClientIpResolver {

    private static final String IP_DESCONOCIDA = "desconocida";
    private static final int LONGITUD_MAXIMA = 64;

    private ClientIpResolver() {
    }

    /**
     * Resuelve la IP del cliente a partir de la petición.
     *
     * @param request petición HTTP; puede ser {@code null}
     * @return IP del cliente o {@code "desconocida"} si no se puede determinar
     */
    public static String resolver(HttpServletRequest request) {
        if (request == null) {
            return IP_DESCONOCIDA;
        }

        String remota = normalizar(request.getRemoteAddr());
        if (remota != null && !esProxyConfiable(remota)) {
            return remota;
        }

        String realIp = normalizar(request.getHeader("X-Real-IP"));
        if (realIp != null) {
            return realIp;
        }

        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] partes = forwarded.split(",");
            for (int i = partes.length - 1; i >= 0; i--) {
                String candidata = normalizar(partes[i]);
                if (candidata != null) {
                    return candidata;
                }
            }
        }

        return remota != null ? remota : IP_DESCONOCIDA;
    }

    private static boolean esProxyConfiable(String ip) {
        try {
            InetAddress direccion = InetAddress.getByName(ip);
            return direccion.isLoopbackAddress()
                    || direccion.isSiteLocalAddress()
                    || direccion.isLinkLocalAddress();
        } catch (UnknownHostException ex) {
            return false;
        }
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        if (limpio.isEmpty() || "unknown".equalsIgnoreCase(limpio)) {
            return null;
        }
        return limpio.length() > LONGITUD_MAXIMA ? limpio.substring(0, LONGITUD_MAXIMA) : limpio;
    }
}
