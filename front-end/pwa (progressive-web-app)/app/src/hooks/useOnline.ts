import { useSyncExternalStore } from 'react';

function assinar(aoMudar: () => void) {
  window.addEventListener('online', aoMudar);
  window.addEventListener('offline', aoMudar);
  return () => {
    window.removeEventListener('online', aoMudar);
    window.removeEventListener('offline', aoMudar);
  };
}

/*
 * navigator.onLine only knows whether there is a network interface, not
 * whether the internet is reachable. It is used to tell the user, never to
 * decide where data comes from: that is the service worker's job, which
 * falls back to the cache whenever a request actually fails.
 */
export function useOnline(): boolean {
  return useSyncExternalStore(
    assinar,
    () => navigator.onLine,
    () => true,
  );
}
