package pe.limpieza.api.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.limpieza.api.config.AppProperties;

@Configuration
public class PushConfig {

    private static final Logger log = LoggerFactory.getLogger(PushConfig.class);

    /** Sin llaves VAPID no hay sender: las notificaciones quedan desactivadas (503). */
    @Bean
    public PushSender pushSender(AppProperties props) throws Exception {
        AppProperties.Vapid vapid = props.vapid();
        if (vapid == null || !vapid.configured()) {
            log.warn("Notificaciones desactivadas: faltan VAPID_PUBLIC_KEY / VAPID_PRIVATE_KEY / VAPID_SUBJECT.");
            return PushSender.DISABLED;
        }
        return new WebPushSender(vapid);
    }
}
