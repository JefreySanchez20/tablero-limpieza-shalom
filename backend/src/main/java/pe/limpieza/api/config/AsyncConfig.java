package pe.limpieza.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Fase 3: envío de notificaciones en segundo plano y aviso diario de las 6:00. */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}
