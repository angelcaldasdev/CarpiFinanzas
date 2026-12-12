package com.carpifinanzas.dashboard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Genera y valida los enlaces temporales del panel privado.
 *
 * Cuando le escribes /panel al bot, aquí se crea un código aleatorio (token) ligado a TU usuario
 * de Telegram. El código vence a los 60 minutos. Se guarda solo en memoria: si el servidor
 * se reinicia, los enlaces viejos dejan de servir y basta pedir otro con /panel.
 */
@Service
public class PanelTokenServicio {

    private static final Duration DURACION = Duration.ofMinutes(60);

    /** Qué usuario es dueño de un token y hasta cuándo sirve. */
    private record Sesion(String claveUsuario, Instant expira) {
    }

    private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();
    private final SecureRandom azar = new SecureRandom();
    private final String urlPublica;
    private final String tokenDev;
    private final String usuarioDev;

    public PanelTokenServicio(
            @Value("${carpi.url-publica:https://carpifinanzas.onrender.com}") String urlPublica,
            @Value("${carpi.panel-token-dev:}") String tokenDev,
            @Value("${carpi.panel-usuario-dev:}") String usuarioDev) {
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
        this.tokenDev = tokenDev;
        this.usuarioDev = usuarioDev;
    }

    /** Crea un token nuevo para esa persona y devuelve el enlace completo del panel. */
    public String generarEnlace(String claveUsuario) {
        limpiarVencidos();
        byte[] bytes = new byte[32]; // 256 bits: imposible de adivinar
        azar.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sesiones.put(token, new Sesion(claveUsuario, Instant.now().plus(DURACION)));
        return urlPublica + "/panel?t=" + token;
    }

    /** Devuelve la clave del usuario dueño del token, o vacío si no existe o ya venció. */
    public Optional<String> validar(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        // Atajo SOLO para probar en tu PC: se activa si defines ambas propiedades en tu archivo local.
        // En Render NO las definas.
        if (!tokenDev.isBlank() && !usuarioDev.isBlank()
                && MessageDigest.isEqual(tokenDev.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8))) {
            return Optional.of(usuarioDev);
        }
        Sesion sesion = sesiones.get(token);
        if (sesion == null) {
            return Optional.empty();
        }
        if (Instant.now().isAfter(sesion.expira())) {
            sesiones.remove(token);
            return Optional.empty();
        }
        return Optional.of(sesion.claveUsuario());
    }

    private void limpiarVencidos() {
        Instant ahora = Instant.now();
        sesiones.values().removeIf(sesion -> ahora.isAfter(sesion.expira()));
    }
}