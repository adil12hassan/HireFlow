# Security Policy

## Supported versions

HireFlow is pre-release. Security fixes land on the latest `main`.
There are no supported older releases yet.

## Reporting a vulnerability

Please report vulnerabilities privately through GitHub: use the
repository Security tab and "Report a vulnerability" (private
vulnerability reporting) where available. Do not open a public issue
for a security problem, and never include real secrets, tokens,
passwords, or another person's private data in a report.

Tell us what you found, how to reproduce it with your own test
account, and what impact you believe it has. We will acknowledge,
investigate, and fix confirmed issues before public disclosure.

## Security rules for contributors

- Never commit `.env` files, keys, tokens, or passwords.
- Tokens stay in HttpOnly cookies or secure mobile storage, never in
  JSON responses or browser storage.
- Authorisation is checked server-side on every request; ownership
  comes only from the verified session.
- If you think a secret was exposed, rotate it first, then tell the
  maintainer.
