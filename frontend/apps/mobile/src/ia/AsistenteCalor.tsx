import { useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Modal,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';

import { URL_API } from '../config';
import { colores } from '../theme/colores';
import React from 'react';

interface CeldaCalor {
  name: string;
  latitude: number;
  longitude: number;
  temperatureC: number;
  relativeHumidityPct: number;
  windSpeedKmh: number;
  radiationWm2: number;
  uvIndex: number;
  heatScore: number;
  heatLevel: string;
  observedAt: string;
}

interface RespuestaConsejo {
  zoneName: string;
  advice: string;
  model: string;
}

interface Props {
  token: string;
}

const PREGUNTA_INICIAL = '¿Qué precauciones debería tomar si camino por esta zona?';

/** Asistente preventivo que utiliza las mediciones reales del mapa de calor del servidor. */
export function AsistenteCalor({ token }: Props) {
  const [visible, setVisible] = useState(false);
  const [zonas, setZonas] = useState<CeldaCalor[]>([]);
  const [zonaSeleccionada, setZonaSeleccionada] = useState<CeldaCalor | null>(null);
  const [pregunta, setPregunta] = useState(PREGUNTA_INICIAL);
  const [consejo, setConsejo] = useState<RespuestaConsejo | null>(null);
  const [cargandoZonas, setCargandoZonas] = useState(false);
  const [generando, setGenerando] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const abrirAsistente = async () => {
    setVisible(true);
    setCargandoZonas(true);
    setError(null);
    setConsejo(null);
    setZonas([]);
    setZonaSeleccionada(null);

    try {
      const respuesta = await fetch(`${URL_API}/api/heatmap`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (respuesta.status === 401) {
        throw new Error('Tu sesión ha caducado. Inicia sesión de nuevo.');
      }
      if (!respuesta.ok) {
        throw new Error('No se han podido cargar los datos del mapa de calor.');
      }
      const datos = (await respuesta.json()) as CeldaCalor[];
      setZonas(datos);
      setZonaSeleccionada(datos[0] ?? null);
      if (datos.length === 0) {
        setError('Todavía no hay mediciones disponibles para generar recomendaciones.');
      }
    } catch (fallo) {
      setError(fallo instanceof Error ? fallo.message : 'No se han podido cargar los datos.');
    } finally {
      setCargandoZonas(false);
    }
  };

  const fechaMedicion = useMemo(() => {
    if (!zonaSeleccionada) return null;
    const fecha = new Date(zonaSeleccionada.observedAt);
    return Number.isNaN(fecha.getTime()) ? null : fecha.toLocaleString();
  }, [zonaSeleccionada]);

  const solicitarConsejo = async () => {
    if (!zonaSeleccionada || pregunta.trim().length === 0) return;
    setGenerando(true);
    setError(null);
    setConsejo(null);
    try {
      const respuesta = await fetch(`${URL_API}/api/ai/heat-advice`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          zoneName: zonaSeleccionada.name,
          latitude: zonaSeleccionada.latitude,
          longitude: zonaSeleccionada.longitude,
          temperatureC: zonaSeleccionada.temperatureC,
          relativeHumidityPct: zonaSeleccionada.relativeHumidityPct,
          windSpeedKmh: zonaSeleccionada.windSpeedKmh,
          radiationWm2: zonaSeleccionada.radiationWm2,
          uvIndex: zonaSeleccionada.uvIndex,
          heatScore: zonaSeleccionada.heatScore,
          question: pregunta.trim(),
        }),
      });
      if (respuesta.status === 401) {
        throw new Error('Tu sesión ha caducado. Inicia sesión de nuevo.');
      }
      if (respuesta.status === 503) {
        throw new Error('El asistente de IA no está configurado en el servidor.');
      }
      if (!respuesta.ok) {
        throw new Error('No se ha podido generar el consejo. Inténtalo de nuevo.');
      }
      setConsejo((await respuesta.json()) as RespuestaConsejo);
    } catch (fallo) {
      setError(
        fallo instanceof Error ? fallo.message : 'No se ha podido contactar con el asistente.',
      );
    } finally {
      setGenerando(false);
    }
  };

  return (
    <>
      <Pressable
        accessibilityRole="button"
        disabled={cargandoZonas}
        onPress={() => void abrirAsistente()}
        style={estilos.botonAbrir}
      >
        <Text style={estilos.textoBoton}>Consejos para el calor</Text>
      </Pressable>
      <Modal
        animationType="slide"
        onRequestClose={() => setVisible(false)}
        transparent
        visible={visible}
      >
        <View style={estilos.fondoModal}>
          <View style={estilos.panel}>
            <View style={estilos.cabecera}>
              <Text style={estilos.titulo}>Asistente de prevención del calor</Text>
              <Pressable
                accessibilityRole="button"
                accessibilityLabel="Cerrar asistente"
                onPress={() => setVisible(false)}
              >
                <Text style={estilos.cerrar}>Cerrar</Text>
              </Pressable>
            </View>
            <Text style={estilos.descripcion}>
              Selecciona una zona del mapa de calor y pregunta qué precauciones puedes tomar.
            </Text>
            {cargandoZonas ? (
              <ActivityIndicator accessibilityLabel="Cargando mediciones" color={colores.verde} />
            ) : (
              <>
                <Text style={estilos.etiqueta}>Zona</Text>
                <ScrollView horizontal contentContainerStyle={estilos.listaZonas}>
                  {zonas.map((zona, indice) => (
                    <Pressable
                      accessibilityRole="button"
                      accessibilityState={{
                        selected:
                          zonaSeleccionada?.name === zona.name &&
                          zonaSeleccionada?.latitude === zona.latitude,
                      }}
                      key={`${zona.name}-${zona.latitude}-${zona.longitude}-${indice}`}
                      onPress={() => {
                        setZonaSeleccionada(zona);
                        setConsejo(null);
                      }}
                      style={[
                        estilos.zona,
                        zonaSeleccionada === zona && estilos.zonaSeleccionada,
                      ]}
                    >
                      <Text style={estilos.textoZona}>{zona.name}</Text>
                      <Text style={estilos.puntuacion}>
                        Riesgo estimado: {Math.round(zona.heatScore)}/100
                      </Text>
                    </Pressable>
                  ))}
                </ScrollView>
                {zonaSeleccionada ? (
                  <Text style={estilos.datosZona}>
                    {zonaSeleccionada.temperatureC.toFixed(1)} °C · UV{' '}
                    {zonaSeleccionada.uvIndex.toFixed(1)} · Humedad{' '}
                    {zonaSeleccionada.relativeHumidityPct.toFixed(0)} %
                    {fechaMedicion ? `\nMedición: ${fechaMedicion}` : ''}
                  </Text>
                ) : null}
                <Text style={estilos.etiqueta}>Tu pregunta</Text>
                <TextInput
                  accessibilityLabel="Pregunta sobre prevención del calor"
                  maxLength={500}
                  multiline
                  onChangeText={setPregunta}
                  placeholder="¿Qué precauciones debería tomar?"
                  style={estilos.entrada}
                  value={pregunta}
                />
                <Pressable
                  accessibilityRole="button"
                  disabled={!zonaSeleccionada || pregunta.trim().length === 0 || generando}
                  onPress={solicitarConsejo}
                  style={[
                    estilos.botonEnviar,
                    (!zonaSeleccionada || pregunta.trim().length === 0 || generando) &&
                      estilos.botonDeshabilitado,
                  ]}
                >
                  {generando ? (
                    <ActivityIndicator color={colores.blanco} />
                  ) : (
                    <Text style={estilos.textoEnviar}>Generar recomendación</Text>
                  )}
                </Pressable>
              </>
            )}
            {error ? (
              <Text accessibilityRole="alert" style={estilos.error}>
                {error}
              </Text>
            ) : null}
            {consejo ? (
              <View style={estilos.tarjetaConsejo}>
                <Text style={estilos.tituloConsejo}>{consejo.zoneName}</Text>
                <Text style={estilos.textoConsejo}>{consejo.advice}</Text>
                <Text style={estilos.nota}>
                  Consejo generado por IA. No sustituye las alertas oficiales ni el asesoramiento
                  sanitario.
                </Text>
              </View>
            ) : null}
          </View>
        </View>
      </Modal>
    </>
  );
}

const estilos = StyleSheet.create({
  botonAbrir: {
    position: 'absolute',
    left: 12,
    bottom: 112,
    zIndex: 2,
    backgroundColor: colores.tarjeta,
    borderColor: colores.borde,
    borderWidth: 1,
    borderRadius: 16,
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  textoBoton: { color: colores.verde, fontSize: 13, fontWeight: '700' },
  fondoModal: {
    flex: 1,
    justifyContent: 'flex-end',
    backgroundColor: 'rgba(0,0,0,0.35)',
  },
  panel: {
    maxHeight: '88%',
    backgroundColor: colores.fondo,
    borderTopLeftRadius: 22,
    borderTopRightRadius: 22,
    padding: 20,
    gap: 12,
  },
  cabecera: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 12,
  },
  titulo: { flex: 1, color: colores.textoPrincipal, fontSize: 18, fontWeight: '700' },
  cerrar: { color: colores.verde, fontWeight: '700', padding: 6 },
  descripcion: { color: colores.textoSecundario, fontSize: 13 },
  etiqueta: { color: colores.textoPrincipal, fontWeight: '700', marginTop: 4 },
  listaZonas: { gap: 8, paddingVertical: 4 },
  zona: {
    backgroundColor: colores.blanco,
    borderColor: colores.borde,
    borderWidth: 1,
    borderRadius: 12,
    padding: 10,
    minWidth: 130,
  },
  zonaSeleccionada: { borderColor: colores.verde, borderWidth: 2 },
  textoZona: { color: colores.textoPrincipal, fontWeight: '700' },
  puntuacion: { color: colores.textoSecundario, fontSize: 11, marginTop: 4 },
  datosZona: { color: colores.textoSecundario, fontSize: 12 },
  entrada: {
    minHeight: 76,
    maxHeight: 120,
    textAlignVertical: 'top',
    borderColor: colores.borde,
    borderWidth: 1,
    borderRadius: 12,
    backgroundColor: colores.blanco,
    padding: 12,
    color: colores.textoPrincipal,
  },
  botonEnviar: {
    backgroundColor: colores.verde,
    borderRadius: 12,
    padding: 13,
    alignItems: 'center',
  },
  botonDeshabilitado: { opacity: 0.5 },
  textoEnviar: { color: colores.blanco, fontWeight: '700' },
  error: { color: colores.error, fontSize: 13 },
  tarjetaConsejo: {
    backgroundColor: colores.blanco,
    borderColor: colores.borde,
    borderWidth: 1,
    borderRadius: 14,
    padding: 14,
    gap: 8,
  },
  tituloConsejo: { color: colores.textoPrincipal, fontWeight: '700', fontSize: 16 },
  textoConsejo: { color: colores.textoPrincipal, lineHeight: 21 },
  nota: { color: colores.textoSecundario, fontSize: 11 },
});
