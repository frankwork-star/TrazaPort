package cl.trazaport.config;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/** Ventana deslizante en memoria: máximo N intentos por clave (IP) en la ventana. */
public class LoginRateLimiter {

    private final int maximo;
    private final long ventanaMs;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> intentos = new ConcurrentHashMap<>();

    public LoginRateLimiter(int maximo, long ventanaMs, Clock clock) {
        this.maximo = maximo;
        this.ventanaMs = ventanaMs;
        this.clock = clock;
    }

    /** Devuelve true si el intento está permitido (y lo cuenta). */
    public boolean permitir(String clave) {
        long ahora = clock.millis();
        if (intentos.size() > 10_000) {
            limpiar(ahora);
        }
        Deque<Long> cola = intentos.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (cola) {
            while (!cola.isEmpty() && ahora - cola.peekFirst() >= ventanaMs) {
                cola.pollFirst();
            }
            if (cola.size() >= maximo) {
                return false;
            }
            cola.addLast(ahora);
            return true;
        }
    }

    private void limpiar(long ahora) {
        intentos.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                Long ultimo = e.getValue().peekLast();
                return ultimo == null || ahora - ultimo >= ventanaMs;
            }
        });
    }
}
