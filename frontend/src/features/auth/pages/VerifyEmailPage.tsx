import { authApi } from '../api';
import { TokenLinkPage } from './TokenLinkPage';

export function VerifyEmailPage() {
  return (
    <TokenLinkPage
      title="Verify your email"
      action={authApi.verifyEmail}
      success="Your email address is verified."
    />
  );
}
