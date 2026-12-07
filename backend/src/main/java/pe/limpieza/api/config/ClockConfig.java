package pe.limpieza.api.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.limpieza.api.common.TimeUtils;

@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(TimeUtils.LIMA);
    }
}
