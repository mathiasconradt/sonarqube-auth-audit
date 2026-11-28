# SonarQube Auth Audit

[![Build](https://github.com/mathiasconradt/sonarqube-auth-audit/actions/workflows/build.yml/badge.svg)](https://github.com/mathiasconradt/sonarqube-auth-audit/actions/workflows/build.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=mathiasconradt_sonarqube-auth-audit&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=mathiasconradt_sonarqube-auth-audit)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

`sonarqube-auth-audit` is a local proof of concept Java startup agent for observing selected SonarQube Server authentication events while keeping the SonarQube web process at `INFO` logging.

It writes compact stdout lines for successful interactive logins and explicit logouts:

```text
SQ_AUTH_AUDIT {"timestamp":"...","event":"login_success","username":"..."}
SQ_AUTH_AUDIT {"timestamp":"...","event":"logout_success","username":"..."}
```

## Disclaimer

This is a version-specific experiment. It is **not** a supported SonarQube plugin, is **not** provided or supported by Sonar, and does **not** modify SonarQube's native audit export.

The PoC was verified against SonarQube Server `2026.5.2.132813`. Re-verify class signatures and call paths before using it with any other version.

## What it records

The agent instruments the verified implementation class:

```java
org.sonar.server.authentication.event.AuthenticationEventImpl.loginSuccess(
  HttpRequest request,
  String username,
  AuthenticationEvent.Source source)

org.sonar.server.authentication.event.AuthenticationEventImpl.logoutSuccess(
  HttpRequest request,
  String username)
```

Recorded successful login sources:

- `FORM` — local username/password form login
- `OAUTH2` — OAuth2 identity providers such as GitHub OAuth
- `SSO` — SAML/SSO-style successful login source in the SonarQube authentication event model

Recorded logout source:

- explicit `logoutSuccess(...)`

Intentionally excluded:

- failed login attempts
- per-request API authentication
- basic auth
- SonarQube user-token auth
- GitHub webhook auth
- session-expiry inference
- request serialization, cookies, headers, tokens, credentials, or IP addresses

Diagnostic markers are separate:

```text
SQ_AUTH_AUDIT_AGENT {"event":"startup",...}
SQ_AUTH_AUDIT_AGENT {"event":"transformed",...}
```

`startup` means the agent JAR loaded. `transformed` means the verified hook matched.

## Requirements

- SonarQube Server `2026.5.2.132813` for the verified PoC target
- Java 11+ to compile the agent
- Maven 3.8+
- Docker Compose for the included opt-in override workflow

## Build and test

```bash
mvn -f agent/pom.xml clean verify
```

The integration test starts a forked JVM with the packaged shaded JAR via `-javaagent`. It verifies:

- successful `FORM`, `OAUTH2`, and `SSO` login source capture
- explicit logout capture
- missing username handling
- newline/control-character-safe JSON output
- suppression of unrelated, token, and webhook paths

The shaded agent is built at:

```text
agent/target/sonarqube-auth-audit-agent-0.1.0-SNAPSHOT.jar
```

## GitHub Actions

- **Build** runs `mvn -f agent/pom.xml clean verify`, uploads the shaded agent JAR as a workflow artifact, and creates a GitHub Release with the JAR for tags matching `v*`.
- **SonarQube** runs the same Maven verification and then executes SonarQube analysis using repository secrets:
  - `SONAR_HOST_URL`
  - `SONAR_TOKEN`

The SonarQube project key is configured in `sonar-project.properties` as `mathiasconradt_sonarqube-auth-audit`.

## Run with Docker Compose

The repository includes a reversible Compose override that mounts the agent JAR read-only and appends `-javaagent` via `SONAR_WEB_JAVAADDITIONALOPTS`.

Set these paths for your local environment:

```bash
export SONARQUBE_AUTH_AUDIT_REPO="$PWD"
export SONARQUBE_COMPOSE_FILE=/path/to/your/sonarqube/docker-compose.yml
```

Start or recreate only the SonarQube service with the override:

```bash
docker compose \
  -f "$SONARQUBE_COMPOSE_FILE" \
  -f compose.sonarqube-auth-audit.yml \
  up -d --force-recreate sonarqube
```

Follow the audit markers:

```bash
docker logs -f sonarqube | grep 'SQ_AUTH_AUDIT'
```

Check readiness:

```bash
curl -fsS http://localhost:9000/api/system/status
```

## Smoke test

Use `http://localhost:9000` only.

1. Wrong password for a real user → no event expected.
2. Successful local form login → exactly one `login_success`.
3. Successful GitHub OAuth login → exactly one `login_success` through `OAUTH2`.
4. Successful SAML/SSO login → expected `login_success` through `SSO`; verify with the actual IdP flow.
5. Browse UI and call authenticated APIs → no extra `login_success` from token/API auth.
6. Explicit logout → exactly one `logout_success`.

## Roll back

Run your base Compose file without the override:

```bash
docker compose \
  -f "$SONARQUBE_COMPOSE_FILE" \
  up -d --force-recreate sonarqube
```

Do **not** run `down -v` unless you intentionally want to delete SonarQube data volumes.

## Project layout

```text
agent/                              Maven project for the Java agent
agent/src/main/java/.../Agent.java  premain, Byte Buddy matchers, advice
agent/src/main/java/.../AuditJson.java
                                    source filtering and JSON line writer
compose.sonarqube-auth-audit.yml    opt-in Docker Compose override
docs/                               generated customer deck assets; PPTX/PDF are ignored
```

Generated PowerPoint and PDF files under `docs/` are intentionally ignored and are not part of the repository.

## Safety notes

- The agent observes successful method calls only; it does not change method arguments, return values, exceptions, or authentication behavior.
- It never serializes the HTTP request.
- It does not inspect credentials, cookies, headers, tokens, or IP addresses.
- Instrumentation errors are non-fatal and are written as `SQ_AUTH_AUDIT_AGENT` diagnostics.
- There is no dynamic attach, no network exporter, and no session-expiry inference.

## Contact

Mathias Conradt

## License

Licensed under the **Apache License, Version 2.0** — see [LICENSE](LICENSE).
