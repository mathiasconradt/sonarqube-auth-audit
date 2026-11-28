package org.sonar.server.authentication.event;

public interface AuthenticationEvent {
  final class Source {
    private final Method method;

    public Source(Method method) {
      this.method = method;
    }

    public Method getMethod() {
      return method;
    }
  }

  enum Method {
    FORM,
    OAUTH2,
    SSO,
    GITHUB_WEBHOOK,
    SONARQUBE_TOKEN
  }
}
