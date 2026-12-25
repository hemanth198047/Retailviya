# Security
In place: BCrypt (cost 12); lockout for 15 minutes after 5 wrong passwords; revocable sessions; deactivation ends
sessions; role permissions checked on the server; CSP and referrer headers; HTTPS with HSTS in staging and prod;
parameterised SQL; upload type, size and pixel limits; CSV formula neutralising; audit trail; secrets generated per
environment and git-ignored.

Not yet: password reset, email verification, MFA, per-IP rate limiting (a locked account can be locked on purpose by
someone who knows its email), malware scanning, dependency scanning in CI, encryption at rest (use an encrypted disk),
an independent security review. Turn `ALLOW_REGISTRATION=false` on a public server after registering.
