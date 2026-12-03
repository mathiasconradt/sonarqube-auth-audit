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

![Local SonarQube stdout audit evidence](docs/assets/sonarqube-auth-audit-log-evidence.png)

## Disclaimer

This is a version-specific experiment. It is **not** a supported SonarQube plugin, is **not** provided or supported by Sonar, and does **not** modify SonarQube's native audit export.

The PoC was verified against SonarQube Server `2026.5.x`. Although this internal authentication hook is unlikely to change frequently, re-check the startup markers after SonarQube upgrades before relying on the output for audit evidence.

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
- `OAUTH2` — OAuth2 identity providers such as GitHub OAuth, **and SAML** (SonarQube's `SamlIdentityProvider` implements `OAuth2IdentityProvider`); both verified in the PoC lab
- `SSO` — HTTP-header SSO via a reverse proxy (`HttpHeadersAuthentication`); not tested in the PoC lab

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

`startup` means the agent JAR loaded. `transformed` means the verified hook matched. In Docker, the `startup` line may not appear in `docker logs`; check for `transformed` after every restart or upgrade. Although the hook is unlikely to change frequently, this confirms the agent still matched the expected internal class.

## Requirements

- SonarQube Server `2026.5.x` for the verified PoC target
- Java 11+ to compile the agent
- Maven 3.8+
- Docker Compose for the included opt-in override workflow (verified), or a ZIP installation (not verified in this PoC)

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

## Deploy to an existing SonarQube Server

The local PoC commands below assume the SonarQube Server web UI is reachable at `http://localhost:9000`. If your server is exposed on a different host or port, replace `<SQS_HOST>:<SQS_PORT>` with that SonarQube Server base URL host and port.

Placeholders used below:

| Placeholder | Meaning | PoC lab value |
|---|---|---|
| `<SQS_HOST>:<SQS_PORT>` | Base URL host and port of your SonarQube Server | `localhost:9000` |
| `<SONARQUBE_HOME>` | SonarQube installation directory (ZIP install only) | n/a |

The agent is a startup agent: it is attached to the SonarQube **web** process JVM with `-javaagent` and needs a restart. It is **not** a plugin, so never put the JAR in `extensions/plugins/`.

### Option A: Docker Compose (verified)

The repository includes a reversible Compose override that mounts the agent JAR read-only and appends `-javaagent` via `SONAR_WEB_JAVAADDITIONALOPTS`. The base Compose file stays unchanged.

The JAR must exist on the Docker host that runs SonarQube (build it there, or copy `agent/target/sonarqube-auth-audit-agent-0.1.0-SNAPSHOT.jar` and point `SONARQUBE_AUTH_AUDIT_REPO` at the directory that contains `agent/target/`).

> `${SONAR_WEB_JAVAADDITIONALOPTS:-}` in the override is read from your shell environment, not from the base Compose file. If your base file already sets `SONAR_WEB_JAVAADDITIONALOPTS`, copy that value into the override, or it will be replaced.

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

Check SonarQube Server readiness:

```bash
curl -fsS http://<SQS_HOST>:<SQS_PORT>/api/system/status
```

### Option B: ZIP installation (not verified in this PoC)

```bash
cp agent/target/sonarqube-auth-audit-agent-0.1.0-SNAPSHOT.jar \
  <SONARQUBE_HOME>/extensions/sonarqube-auth-audit-agent.jar
```

Add to `<SONARQUBE_HOME>/conf/sonar.properties` (append to an existing value instead of replacing it):

```properties
sonar.web.javaAdditionalOpts=-javaagent:<SONARQUBE_HOME>/extensions/sonarqube-auth-audit-agent.jar
```

Restart SonarQube, for example:

```bash
<SONARQUBE_HOME>/bin/linux-x86-64/sonar.sh restart
```

Then search the SonarQube logs for the markers. The exact log file is not verified in this PoC:

```bash
grep -r 'SQ_AUTH_AUDIT' <SONARQUBE_HOME>/logs/
```

Kubernetes/Helm and Data Center Edition deployments are not covered by this PoC.

## Smoke test

Use the SonarQube Server web UI at `http://<SQS_HOST>:<SQS_PORT>` (local PoC assumption: `http://localhost:9000`).

1. Wrong password for a real user → no event expected.
2. Successful local form login → exactly one `login_success`.
3. Successful GitHub OAuth login → exactly one `login_success` through `OAUTH2`.
4. Successful SAML login → exactly one `login_success` (reported by SonarQube as source `OAUTH2`). HTTP-header SSO would report `SSO`; not tested in the PoC lab.
5. Browse UI and call authenticated APIs → no extra `login_success` from token/API auth.
6. Explicit logout → exactly one `logout_success`.

## Roll back

Docker Compose: run your base Compose file without the override:

```bash
docker compose \
  -f "$SONARQUBE_COMPOSE_FILE" \
  up -d --force-recreate sonarqube
```

ZIP installation: remove the `-javaagent:...` entry from `sonar.web.javaAdditionalOpts` and restart SonarQube.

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

LinkedIn: https://www.linkedin.com/in/mathiasconradt/

X: https://x.com/mathiasconradt

## License

Licensed under the **Apache License, Version 2.0** — see [LICENSE](LICENSE).
