package org.sonar.server.authentication.event;

import org.sonar.api.server.http.HttpRequest;

public class AuthenticationEventImpl implements AuthenticationEvent {
  public void loginSuccess(HttpRequest request, String username, Source source) {
    // Fixture method intentionally empty: the forked JVM test verifies agent advice observes this call.
  }

  public void logoutSuccess(HttpRequest request, String username) {
    // Fixture method intentionally empty: the forked JVM test verifies agent advice observes this call.
  }

  public void loginFailure(HttpRequest request, String reason) {
    // Fixture method intentionally empty: failed logins must not produce audit output in this PoC.
  }

  public void unrelated(HttpRequest request, String marker) {
    // Fixture method intentionally empty: unrelated calls must not produce audit output in this PoC.
  }
}
