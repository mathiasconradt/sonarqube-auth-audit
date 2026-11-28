package local.sonarqubeauthaudit.agent;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SonarQubeAuthAuditAgentIT {
  @Test
  void packagedAgentRecordsOnlyVerifiedSuccessMethods() throws Exception {
    Path agentJar = Path.of(System.getProperty("agent.jar"));
    assertTrue(agentJar.toFile().isFile(), "packaged agent jar missing: " + agentJar);

    List<String> command = new ArrayList<>();
    command.add(javaBin());
    command.add("-javaagent:" + agentJar);
    command.add("-cp");
    command.add(System.getProperty("java.class.path"));
    command.add("local.sonarqubeauthaudit.agent.fixture.FixtureMain");

    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    try (InputStream in = process.getInputStream()) {
      in.transferTo(output);
    }
    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "fixture JVM did not exit");
    assertEquals(0, process.exitValue(), output.toString(StandardCharsets.UTF_8));

    String text = output.toString(StandardCharsets.UTF_8);
    assertTrue(text.contains("SQ_AUTH_AUDIT_AGENT"));
    assertTrue(text.contains("\"event\":\"startup\""));
    assertTrue(text.contains("\"event\":\"transformed\""));
    assertTrue(text.contains("org.sonar.server.authentication.event.AuthenticationEventImpl"));

    List<String> auditLines = text.lines()
      .filter(line -> line.startsWith("SQ_AUTH_AUDIT "))
      .collect(Collectors.toList());
    assertEquals(6, auditLines.size(), text);
    assertTrue(auditLines.get(0).contains("\"event\":\"login_success\""));
    assertTrue(auditLines.get(0).contains("\"username\":\"alice\""));
    assertTrue(auditLines.get(1).contains("\"event\":\"login_success\""));
    assertTrue(auditLines.get(1).contains("\"username\":\"github-user\""));
    assertTrue(auditLines.get(2).contains("\"event\":\"login_success\""));
    assertTrue(auditLines.get(2).contains("\"username\":\"saml-user\""));
    assertTrue(auditLines.get(3).contains("\"event\":\"logout_success\""));
    assertTrue(auditLines.get(3).contains("\"username\":\"alice\""));
    assertTrue(auditLines.get(4).contains("\"event\":\"login_success\""));
    assertTrue(auditLines.get(4).contains("\"username\":null"));
    assertTrue(auditLines.get(5).contains("\"event\":\"logout_success\""));
    assertTrue(auditLines.get(5).contains("bob\\nadmin\\t\\u0001"));
    assertFalse(text.contains("wrong-password"), text);
    assertFalse(text.contains("api-request"), text);
    assertFalse(text.contains("webhook-user"), text);
    assertFalse(text.contains("token-user"), text);
  }

  private static String javaBin() {
    return Path.of(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString();
  }

  private static boolean isWindows() {
    return File.separatorChar == '\\';
  }
}
