# Modern application development instructions

- Keep this application as one deployable modular monolith. Organize backend
  features by business module as they are introduced; do not add inter-module
  dependencies without a clear need.
- Keep business rules in application/domain services, not in REST controllers
  or React components.
- Use request/response DTOs at API boundaries. Do not expose JPA entities.
- Use PostgreSQL for application persistence. Do not add MySQL support.
- Treat Flyway migrations as the schema source of truth. Keep Hibernate schema
  management in validation mode; never use `ddl-auto=update` for this project.
- Keep JPA entities and repositories inside their owning business modules, and
  add database constraints for invariants that must hold under concurrency.
- Public account creation assigns only the customer role. Never accept a role or
  authorization decision from a request body.
- Keep browser authentication in Spring Security sessions, protect state-changing
  requests with CSRF tokens, and return DTOs that never include password hashes.
- Never commit credentials, tokens, real customer data, or payment card data.
  Keep local Compose settings in the ignored `infra/.env`; `.env.example` values
  must remain placeholders. Set backend datasource values through local
  environment variables.
- Keep the legacy implementation outside `modern/` intact as a reference.
- Add focused tests for each behavior introduced and run the relevant Maven or
  npm checks before completing a phase.
- Update `modern/README.md` only for features that are implemented and usable.

