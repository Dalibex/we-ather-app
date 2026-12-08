package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapReader;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(RutasProperties.class)
class RutasConfig {

    /**
     * PP-1 y PP-2: {@code /api/rutas} tiene su propia cadena de seguridad, pública y sin el filtro
     * JWT. Responde sin token, y si la petición trae uno ni siquiera se lee: la consulta no puede
     * quedar asociada a la cuenta. Va antes que la cadena general de {@code SecurityConfig}, que
     * atiende el resto de rutas.
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    SecurityFilterChain rutasSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/rutas")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }

    /**
     * PP-3: el mapa de calor se lee en una transacción de solo lectura, así que el cálculo de rutas
     * no puede escribir en la base de datos aunque alguien lo intente por error.
     */
    @Bean
    FuenteMapaCalor fuenteMapaCalor(
            HeatmapReader heatmapReader, PlatformTransactionManager transactionManager) {
        TransactionTemplate soloLectura = new TransactionTemplate(transactionManager);
        soloLectura.setReadOnly(true);
        return () -> soloLectura.execute(estado -> heatmapReader.latest());
    }

    @Bean(destroyMethod = "close")
    OsrmCliente osrmCliente(RutasProperties properties, JsonMapper jsonMapper) {
        return new OsrmCliente(properties.osrm(), jsonMapper);
    }

    @Bean
    RutasService rutasService(
            OsrmCliente osrmCliente, FuenteMapaCalor fuenteMapaCalor, RutasProperties properties) {
        return new RutasService(osrmCliente, fuenteMapaCalor, properties.pesoEquilibrada());
    }

    @Bean
    ValidadorPeticionRuta validadorPeticionRuta(JsonMapper jsonMapper, RutasProperties properties) {
        return new ValidadorPeticionRuta(jsonMapper, properties.limiteMalaga());
    }

    @Bean
    LimitadorPorCliente limitadorPorCliente(RutasProperties properties) {
        return new LimitadorPorCliente(properties.limitePeticiones(), Clock.systemUTC());
    }

    @Bean
    RegistroAccesos registroAccesos() {
        return new RegistroAccesos(Clock.systemUTC());
    }
}
