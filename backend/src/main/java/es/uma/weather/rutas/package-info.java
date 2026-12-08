/**
 * Cálculo de las rutas a pie (HU-08, HU-09, HU-10): {@code POST /api/rutas} devuelve la ruta más
 * corta, la más fresca y una equilibrada entre las alternativas que calcula el OSRM alojado por
 * WEather, con la exposición al calor estimada sobre el último mapa de calor.
 *
 * <p>Aplica los patrones del modelo de seguridad del módulo ({@code security-dsm.puml}):
 *
 * <ul>
 *   <li>P1 Validación de entradas: {@link es.uma.weather.rutas.ValidadorPeticionRuta}.
 *   <li>P2 Minimización y anonimato: acceso sin cuenta ({@link es.uma.weather.rutas.RutasConfig}),
 *       ninguna escritura en la base de datos, ninguna coordenada en los logs ni en los errores, y
 *       las coordenadas solo viajan al OSRM de la configuración ({@link
 *       es.uma.weather.rutas.OsrmCliente}).
 *   <li>P3 Limitación de peticiones: {@link es.uma.weather.rutas.LimitadorPorCliente} y {@link
 *       es.uma.weather.rutas.RegistroAccesos}.
 * </ul>
 *
 * <p>Los parámetros están en {@code weather.rutas} de application.yaml ({@link
 * es.uma.weather.rutas.RutasProperties}).
 */
package es.uma.weather.rutas;
