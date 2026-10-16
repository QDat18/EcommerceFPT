import type { QueryClient } from '@tanstack/react-query';
import type { AuthSession } from './types';
export const sessionKey = ['auth', 'session'] as const;
export async function replaceSession(client: QueryClient, session: AuthSession) {
  // Keep the session Query alive: mounted observers (including the cart bridge)
  // must receive the new identity, rather than observe a removed Query forever.
  await client.cancelQueries();
  client.removeQueries({ predicate: query => query.queryKey[0] !== 'auth' });
  client.setQueryData<AuthSession>(sessionKey, session);
}
