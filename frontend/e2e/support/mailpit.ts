const MAILPIT = process.env.E2E_MAILPIT_URL ?? 'http://localhost:8025';

interface Summary {
  ID: string;
  Subject: string;
}

/** Waits for the newest email to `to` whose subject contains `subject`; returns its text body. */
export async function awaitEmail(to: string, subject: string): Promise<string> {
  for (let attempt = 0; attempt < 40; attempt++) {
    const search = (await (
      await fetch(`${MAILPIT}/api/v1/search?query=${encodeURIComponent(`to:${to}`)}`)
    ).json()) as {
      messages: Summary[];
    };
    const match = search.messages.find((message) => message.Subject.includes(subject));
    if (match) {
      const message = (await (await fetch(`${MAILPIT}/api/v1/message/${match.ID}`)).json()) as {
        Text: string;
      };
      return message.Text;
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  throw new Error(`No email "${subject}" for ${to}`);
}

/** The first link in `text` starting with `prefix` (e.g. the SPA's /verify-email#token=… link). */
export function linkIn(text: string, path: string): string {
  const match = new RegExp(`https?://[^\\s]+${path}#token=[\\w-]+`).exec(text);
  if (!match) {
    throw new Error(`No ${path} link in email`);
  }
  return match[0];
}
