package pe.limpieza.api.push;

/** Envía un mensaje Web Push ya cifrado. Devuelve el código HTTP del servicio de push. */
public interface PushSender {

    int send(PushSubscription sub, String payloadJson) throws Exception;

    default boolean enabled() {
        return true;
    }

    /** Sin llaves VAPID. */
    PushSender DISABLED = new PushSender() {
        @Override
        public int send(PushSubscription sub, String payloadJson) {
            return 0;
        }

        @Override
        public boolean enabled() {
            return false;
        }
    };
}
