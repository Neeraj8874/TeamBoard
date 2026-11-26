import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import type { ReactElement } from 'react';
import { createMemoryRouter, RouterProvider, type RouteObject } from 'react-router';
import { AuthProvider } from '@/shared/auth/AuthContext';
import { SudoProvider } from '@/shared/auth/sudo';

export function testQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
}

/** Renders routes inside the app's providers, starting at `path`. */
export function renderRoutes(routes: RouteObject[], path = '/') {
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  const view = render(
    <QueryClientProvider client={testQueryClient()}>
      <AuthProvider>
        <SudoProvider>
          <RouterProvider router={router} />
        </SudoProvider>
      </AuthProvider>
    </QueryClientProvider>,
  );
  return { router, ...view };
}

/** Renders one element inside the providers (no routes needed). */
export function renderWithProviders(element: ReactElement) {
  return renderRoutes([{ path: '/', element }]);
}
