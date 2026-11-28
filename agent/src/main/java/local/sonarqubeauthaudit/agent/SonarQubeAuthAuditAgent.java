package local.sonarqubeauthaudit.agent;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.DynamicType;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.utility.JavaModule;

import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;

import static net.bytebuddy.matcher.ElementMatchers.nameStartsWith;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;
import static net.bytebuddy.matcher.ElementMatchers.returns;

public final class SonarQubeAuthAuditAgent {
  private static final String TARGET_CLASS = "org.sonar.server.authentication.event.AuthenticationEventImpl";
  private static final String HTTP_REQUEST = "org.sonar.api.server.http.HttpRequest";
  private static final String SOURCE = "org.sonar.server.authentication.event.AuthenticationEvent$Source";

  private SonarQubeAuthAuditAgent() {
  }

  public static void premain(String agentArgs, Instrumentation instrumentation) {
    try {
      AuditJson.writeDiagnostic("startup", null);

      ElementMatcher.Junction<MethodDescription> loginSuccess = named("loginSuccess")
        .and(returns(void.class))
        .and(takesArguments(3))
        .and(takesArgument(0, named(HTTP_REQUEST)))
        .and(takesArgument(1, String.class))
        .and(takesArgument(2, named(SOURCE)));

      ElementMatcher.Junction<MethodDescription> logoutSuccess = named("logoutSuccess")
        .and(returns(void.class))
        .and(takesArguments(2))
        .and(takesArgument(0, named(HTTP_REQUEST)))
        .and(takesArgument(1, String.class));

      new AgentBuilder.Default()
        .ignore(nameStartsWith("net.bytebuddy.")
          .or(nameStartsWith("local.sonarqubeauthaudit.shaded."))
          .or(nameStartsWith("local.sonarqubeauthaudit.agent.")))
        .type(named(TARGET_CLASS))
        .transform((builder, typeDescription, classLoader, module, protectionDomain) -> builder
          .visit(Advice.to(LoginSuccessAdvice.class).on(loginSuccess))
          .visit(Advice.to(LogoutSuccessAdvice.class).on(logoutSuccess)))
        .with(new AgentBuilder.Listener() {
          @Override
          public void onDiscovery(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {
          }

          @Override
          public void onTransformation(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module,
                                       boolean loaded, DynamicType dynamicType) {
            if (TARGET_CLASS.equals(typeDescription.getName())) {
              AuditJson.writeDiagnostic("transformed", typeDescription.getName());
            }
          }

          @Override
          public void onIgnored(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded) {
          }

          @Override
          public void onError(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded, Throwable throwable) {
            if (TARGET_CLASS.equals(typeName)) {
              AuditJson.writeDiagnostic("error", throwable.getClass().getName());
            }
          }

          @Override
          public void onComplete(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {
          }
        })
        .installOn(instrumentation);
    } catch (Throwable t) {
      AuditJson.writeDiagnostic("error", t.getClass().getName());
    }
  }

  public static final class LoginSuccessAdvice {
    private LoginSuccessAdvice() {
    }

    @Advice.OnMethodEnter(suppress = Throwable.class)
    public static void onEnter(@Advice.Argument(value = 1, readOnly = true) String username,
                               @Advice.Argument(value = 2, readOnly = true) Object source) {
      if (AuditJson.isVerifiedInteractiveLoginSource(source)) {
        AuditJson.writeAuthEvent("login_success", username);
      }
    }
  }

  public static final class LogoutSuccessAdvice {
    private LogoutSuccessAdvice() {
    }

    @Advice.OnMethodEnter(suppress = Throwable.class)
    public static void onEnter(@Advice.Argument(value = 1, readOnly = true) String username) {
      AuditJson.writeAuthEvent("logout_success", username);
    }
  }
}
