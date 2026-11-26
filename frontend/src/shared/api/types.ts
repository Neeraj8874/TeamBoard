import type { components } from './schema';

/** Every schema of the backend's OpenAPI document; generated, never hand-written (`npm run gen:api`). */
export type Schemas = components['schemas'];

/** A schema by name, e.g. `Api<'TaskResponse'>`. */
export type Api<Name extends keyof Schemas> = Schemas[Name];

/** A page of `T`, as every list endpoint returns it. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
