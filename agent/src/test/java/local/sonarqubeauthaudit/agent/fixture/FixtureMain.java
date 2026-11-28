package local.sonarqubeauthaudit.agent.fixture;

import org.sonar.api.server.http.HttpRequest;
import org.sonar.server.authentication.event.AuthenticationEvent;
import org.sonar.server.authentication.event.AuthenticationEventImpl;

public final class FixtureMain {
  private FixtureMain() {
  }

  public static void main(String[] args) {
    AuthenticationEventImpl event = new AuthenticationEventImpl();
    HttpRequest request = new HttpRequest() { };
    AuthenticationEvent.Source formSource = new AuthenticationEvent.Source(AuthenticationEvent.Method.FORM);
    AuthenticationEvent.Source oauth2Source = new AuthenticationEvent.Source(AuthenticationEvent.Method.OAUTH2);
    AuthenticationEvent.Source ssoSource = new AuthenticationEvent.Source(AuthenticationEvent.Method.SSO);
    AuthenticationEvent.Source webhookSource = new AuthenticationEvent.Source(AuthenticationEvent.Method.GITHUB_WEBHOOK);
    AuthenticationEvent.Source tokenSource = new AuthenticationEvent.Source(AuthenticationEvent.Method.SONARQUBE_TOKEN);

    event.loginFailure(request, "wrong-password");
    event.loginSuccess(request, "alice", formSource);
    event.loginSuccess(request, "github-user", oauth2Source);
    event.loginSuccess(request, "saml-user", ssoSource);
    event.loginSuccess(request, "webhook-user", webhookSource);
    event.loginSuccess(request, "token-user", tokenSource);
    event.unrelated(request, "api-request");
    event.logoutSuccess(request, "alice");
    event.loginSuccess(request, null, formSource);
    event.logoutSuccess(request, "bob\nadmin\t\u0001");
  }
}
