package com.finca.gestionfinca.Config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Maneja el inicio de sesión con una cookie FIRMADA (no se guarda nada en memoria del servidor).
 *
 * ¿Por qué así y no con una sesión normal? En Render gratis el servidor se reinicia cuando "se duerme".
 * Una sesión normal vive en memoria y se perdería en cada reinicio: tu padre tendría que volver a
 * escribir la clave cada rato. La cookie firmada sobrevive a los reinicios.
 *
 * La cookie tiene: usuario | fecha de vencimiento | firma.
 * La firma (HMAC-SHA256) se calcula con una llave derivada de APP_CLAVE: nadie puede fabricar
 * una cookie válida sin conocer la clave, y si cambias APP_CLAVE todas las sesiones se cierran.
 */
@Service
public class SesionService {

    public static final String NOMBRE_COOKIE = "finca_sesion";
    private static final Duration DURACION_SESION = Duration.ofDays(30);

    // Protección contra adivinar la clave: 5 intentos fallidos bloquean esa IP 10 minutos.
    private static final int MAX_INTENTOS = 5;
    private static final Duration BLOQUEO = Duration.ofMinutes(10);

    private final String usuario;
    private final String clave;
    private final boolean cookieSegura;
    private final byte[] llaveFirma;
    private final Map<String, Intentos> intentosPorIp = new ConcurrentHashMap<>();

    private record Intentos(int fallidos, Instant bloqueadoHasta) {}

    public SesionService(
            @Value("${app.seguridad.usuario:admin}") String usuario,
            @Value("${app.seguridad.clave:}") String clave,
            @Value("${app.seguridad.cookie-segura:false}") boolean cookieSegura) {
        this.usuario = usuario;
        this.clave = clave == null ? "" : clave;
        this.cookieSegura = cookieSegura;
        this.llaveFirma = sha256(("firma-sesion:" + this.clave).getBytes(StandardCharsets.UTF_8));
    }

    public boolean estaConfigurada() {
        return !clave.isBlank();
    }

    // ==========================================
    // LOGIN / LOGOUT
    // ==========================================

    /** Devuelve null si el login fue correcto; si no, el mensaje de error para mostrar. */
    public String iniciarSesion(String usuarioIngresado, String claveIngresada, String ip, HttpServletResponse response) {
        Intentos intentos = intentosPorIp.get(ip);
        if (intentos != null && intentos.bloqueadoHasta() != null && Instant.now().isBefore(intentos.bloqueadoHasta())) {
            long minutos = Math.max(1, Duration.between(Instant.now(), intentos.bloqueadoHasta()).toMinutes() + 1);
            return "Demasiados intentos fallidos. Espera " + minutos + " minuto(s) e intenta de nuevo.";
        }

        boolean usuarioOk = iguales(usuario, usuarioIngresado == null ? "" : usuarioIngresado.trim());
        boolean claveOk = iguales(clave, claveIngresada == null ? "" : claveIngresada);

        if (!(usuarioOk && claveOk)) {
            int fallidos = (intentos == null ? 0 : intentos.fallidos()) + 1;
            Instant bloqueo = fallidos >= MAX_INTENTOS ? Instant.now().plus(BLOQUEO) : null;
            intentosPorIp.put(ip, new Intentos(bloqueo != null ? 0 : fallidos, bloqueo));
            return bloqueo != null
                    ? "Demasiados intentos fallidos. Espera 10 minutos e intenta de nuevo."
                    : "Usuario o contraseña incorrectos.";
        }

        intentosPorIp.remove(ip);
        long expira = Instant.now().plus(DURACION_SESION).getEpochSecond();
        String datos = usuario + "|" + expira;
        String valor = b64(datos.getBytes(StandardCharsets.UTF_8)) + "." + b64(firmar(datos));
        response.addHeader("Set-Cookie", construirCookie(valor, DURACION_SESION.toSeconds()));
        return null;
    }

    public void cerrarSesion(HttpServletResponse response) {
        response.addHeader("Set-Cookie", construirCookie("", 0));
    }

    // ==========================================
    // VALIDACIÓN EN CADA PETICIÓN
    // ==========================================

    public boolean sesionValida(HttpServletRequest request) {
        if (!estaConfigurada() || request.getCookies() == null) return false;
        for (Cookie cookie : request.getCookies()) {
            if (NOMBRE_COOKIE.equals(cookie.getName())) {
                return cookieValida(cookie.getValue());
            }
        }
        return false;
    }

    public String getUsuario() {
        return usuario;
    }

    private boolean cookieValida(String valor) {
        try {
            String[] partes = valor.split("\\.");
            if (partes.length != 2) return false;
            String datos = new String(Base64.getUrlDecoder().decode(partes[0]), StandardCharsets.UTF_8);
            byte[] firmaRecibida = Base64.getUrlDecoder().decode(partes[1]);
            if (!MessageDigest.isEqual(firmaRecibida, firmar(datos))) return false;

            String[] campos = datos.split("\\|");
            return campos.length == 2
                    && campos[0].equals(usuario)
                    && Instant.now().getEpochSecond() < Long.parseLong(campos[1]);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ==========================================
    // AUXILIARES
    // ==========================================

    private String construirCookie(String valor, long maxAgeSegundos) {
        // HttpOnly: el JavaScript no puede leerla. SameSite=Lax: otras páginas no pueden usarla para enviar formularios.
        return NOMBRE_COOKIE + "=" + valor + "; Path=/; Max-Age=" + maxAgeSegundos
                + "; HttpOnly; SameSite=Lax" + (cookieSegura ? "; Secure" : "");
    }

    private byte[] firmar(String datos) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(llaveFirma, "HmacSHA256"));
            return mac.doFinal(datos.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo firmar la sesión", e);
        }
    }

    /** Comparación en tiempo constante (no revela cuántos caracteres coinciden). */
    private static boolean iguales(String esperado, String recibido) {
        return MessageDigest.isEqual(sha256(esperado.getBytes(StandardCharsets.UTF_8)),
                sha256(recibido.getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] sha256(byte[] datos) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(datos);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] datos) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(datos);
    }
}
