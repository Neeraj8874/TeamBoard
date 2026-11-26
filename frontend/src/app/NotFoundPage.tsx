import { Link } from 'react-router';

export function NotFoundPage() {
  return (
    <div className="flex flex-col gap-3">
      <h1 className="text-2xl font-semibold">Page not found</h1>
      <Link to="/" className="text-indigo-700 underline">
        Back to your organizations
      </Link>
    </div>
  );
}
