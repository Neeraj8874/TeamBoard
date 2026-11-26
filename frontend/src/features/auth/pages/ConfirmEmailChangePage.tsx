import { authApi } from '../api';
import { TokenLinkPage } from './TokenLinkPage';

export function ConfirmEmailChangePage() {
  return (
    <TokenLinkPage
      title="Confirm your new email"
      action={authApi.confirmEmailChange}
      success="Your account now uses the new address. Sign in with it from now on."
    />
  );
}
