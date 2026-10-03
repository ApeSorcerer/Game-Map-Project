import { useEffect, useEffectEvent, useState } from 'react';

export type GeolocationState =
  | { status: 'waiting' }
  | { status: 'tracking'; coords: GeolocationCoordinates }
  | { status: 'error'; message: string; coords?: GeolocationCoordinates };

function describeError(error: GeolocationPositionError): string {
  switch (error.code) {
    case error.PERMISSION_DENIED:
      return 'Location permission was denied. Allow location access for this site to appear on the map.';
    case error.POSITION_UNAVAILABLE:
      return 'Your position is unavailable right now.';
    case error.TIMEOUT:
      return 'Finding your position is taking longer than expected…';
    default:
      return error.message;
  }
}

function initialState(): GeolocationState {
  // browsers only expose geolocation on https:// and localhost
  if (!window.isSecureContext) {
    return { status: 'error', message: 'Location needs a secure connection (https or localhost).' };
  }
  if (!('geolocation' in navigator)) {
    return { status: 'error', message: 'This browser does not support geolocation.' };
  }
  return { status: 'waiting' };
}

// Watches the device position while mounted and calls onPosition for every fix.
export function useGeolocation(onPosition: (coords: GeolocationCoordinates) => void): GeolocationState {
  const [state, setState] = useState(initialState);
  const handlePosition = useEffectEvent(onPosition);

  useEffect(() => {
    if (initialState().status === 'error') return;
    const watchId = navigator.geolocation.watchPosition(
      position => {
        setState({ status: 'tracking', coords: position.coords });
        handlePosition(position.coords);
      },
      error =>
        // keep showing the last known position when a later fix fails
        setState(prev => ({
          status: 'error',
          message: describeError(error),
          coords: prev.status === 'waiting' ? undefined : prev.coords,
        })),
      { enableHighAccuracy: true, maximumAge: 5_000, timeout: 20_000 },
    );
    return () => navigator.geolocation.clearWatch(watchId);
  }, []);

  return state;
}
