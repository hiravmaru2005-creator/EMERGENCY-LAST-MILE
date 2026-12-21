# Non-Functional Requirements

## Performance

## Reliability & Data Integrity

## Security & Privacy

- Supabase Auth access tokens are verified on every request (ES256 via JWKS, issuer, audience, expiry). The backend never handles passwords.
- Application roles come only from trusted `app_users` records, never from client input or token metadata.
- Users access only their own records or the records they are assigned to. Changing an identifier in a request must never grant access.
- The API is stateless (bearer tokens only, no sessions or cookies), with JSON 401/403 responses and CORS restricted to configured frontend origins.
- No secrets in source code. Credentials and Supabase settings are supplied through environment variables.
- Details and current limitations: [authentication-and-authorization.md](../security/authentication-and-authorization.md).
