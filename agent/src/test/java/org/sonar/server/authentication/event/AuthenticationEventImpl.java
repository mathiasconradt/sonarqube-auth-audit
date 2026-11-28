package org.sonar.server.authentication.event;

import org.sonar.api.server.http.HttpRequest;

public class AuthenticationEventImpl implements AuthenticationEvent {
  public void loginSuccess(HttpRequest request, String username, Source source) {
  }

  public void logoutSuccess(HttpRequest request, String username) {
  }

  public void loginFailure(HttpRequest request, String reason) {
  }

  public void unrelated(HttpRequest request, String marker) {
  }
}
