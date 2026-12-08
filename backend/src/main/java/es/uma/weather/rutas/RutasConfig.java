package es.uma.weather.rutas;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RutasProperties.class)
class RutasConfig {}
