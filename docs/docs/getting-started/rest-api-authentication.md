---
id: rest-api-authentication
title: REST API Authentication
sidebar_label: REST API Authentication
---

# REST API Authentication

The Tag CICD module exposes REST endpoints for CI/CD automation:

| Endpoint | Method | Permission |
|---|---|---|
| `/data/tag-cicd/tags/export` | `GET` | **Read** |
| `/data/tag-cicd/tags/export` | `POST` | **Write** |
| `/data/tag-cicd/tags/export/modes` | `GET` | **Read** |
| `/data/tag-cicd/tags/config` | `GET` | **Read** |
| `/data/tag-cicd/tags/import` | `POST` | **Write** |
| `/data/tag-cicd/tags/delete` | `DELETE` | **Write** |

## Ignition 8.1

On 8.1 the routes are unauthenticated — call them directly. (Adding auth to the
8.1 routes is tracked as a future hardening item.)

## Ignition 8.3

On 8.3 every gateway data route must declare access control, so these endpoints
require an authenticated identity holding the matching **gateway permission**:

- `GET` routes require the gateway **Read** permission.
- `POST` / `DELETE` routes require the gateway **Write** permission.

`Read` / `Write` resolve to the gateway's Security → `readPermissions` /
`writePermissions`, which by default require the **Administrator** role. An
unauthenticated request returns `401`.

### Recommended: an API token (for CI/CD)

1. **Create an API token** in the Gateway (Config → Security → API Tokens). Note
   the full token string, shown once as `<name>:<secret>`.
2. **Grant the token access.** The token must carry a security level that is
   included in the gateway's `readPermissions` and `writePermissions`. The
   cleanest pattern (mirroring other BW modules) is to add a dedicated `API`
   security level, include it in read/write permissions, and assign it to the
   token. Granting the token the `Administrator` role works too.
3. **Call the API** using the token as **HTTP Basic** credentials — the token
   name is the username and the secret is the password:

   ```bash
   curl -u '<name>:<secret>' \
     https://<gateway>/data/tag-cicd/tags/export/modes

   curl -u '<name>:<secret>' -X POST \
     'https://<gateway>/data/tag-cicd/tags/export?provider=default&baseTagPath=&filePath=data/config/resources/core/ignition/tag-definition&exportMode=native&excludeUdtDefinitions=true&recursive=true'
   ```

### Seeding the token as Infrastructure-as-Code

Gateway security is stored as **config resources** under
`data/config/resources/core/ignition/` (`security-levels/`,
`security-properties/`, `api-token/<name>/`). These resources carry gateway-
generated integrity signatures and a collection manifest, so they **cannot be
hand-authored** — Ignition rejects a partially hand-written `core` resource
collection on startup.

The supported IaC workflow is:

1. Configure the security level, permissions, and API token once on a reference
   gateway (UI or gateway API).
2. **Export** the `core/ignition/{security-levels,security-properties,api-token}`
   resources (e.g. via a gateway backup or the config resource export) — these
   carry valid signatures.
3. Commit those exported resources and bind-mount / restore them into each
   environment's gateway.
4. Distribute the token secret to callers out-of-band (it is never stored on the
   gateway — only a hash is).

The token hash stored in `api-token/<name>/config.json` is
`base64url( SHA-256( base64url_decode(secret) ) )`, if you need to verify a
seeded token matches a known secret.
