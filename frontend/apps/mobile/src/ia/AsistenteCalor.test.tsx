import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';

import { AsistenteCalor } from './AsistenteCalor';
import React from 'react';

const celda = {
  name: 'Centro',
  latitude: 36.7213,
  longitude: -4.4214,
  temperatureC: 36,
  relativeHumidityPct: 55,
  windSpeedKmh: 8,
  radiationWm2: 850,
  uvIndex: 8,
  heatScore: 82,
  heatLevel: 'high',
  observedAt: '2026-12-18T12:00:00Z',
};

describe('AsistenteCalor', () => {
  afterEach(() => jest.restoreAllMocks());

  it('carga mediciones reales y envía la zona seleccionada junto con el JWT', async () => {
    const fetchMock = jest
      .spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce({ ok: true, status: 200, json: async () => [celda] } as Response)
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          zoneName: 'Centro',
          advice: 'Busca sombra y bebe agua.',
          model: 'deepseek-flash',
        }),
      } as Response);

    await render(<AsistenteCalor token="jwt-de-prueba" />);
    await fireEvent.press(screen.getByRole('button', { name: 'Consejos para el calor' }));

    await waitFor(() => expect(screen.getByText('Centro')).toBeOnTheScreen());
    await fireEvent.press(screen.getByRole('button', { name: 'Generar recomendación' }));

    await waitFor(() => expect(screen.getByText('Busca sombra y bebe agua.')).toBeOnTheScreen());
    expect(fetchMock).toHaveBeenNthCalledWith(
      1,
      expect.stringContaining('/api/heatmap'),
      expect.objectContaining({
        headers: expect.objectContaining({ Authorization: 'Bearer jwt-de-prueba' }),
      }),
    );
    expect(fetchMock).toHaveBeenNthCalledWith(
      2,
      expect.stringContaining('/api/ai/heat-advice'),
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({ Authorization: 'Bearer jwt-de-prueba' }),
        body: expect.stringContaining('"zoneName":"Centro"'),
      }),
    );
  });
});
