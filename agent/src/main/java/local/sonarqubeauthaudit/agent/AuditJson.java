package local.sonarqubeauthaudit.agent;

import java.time.Instant;
import java.lang.reflect.Method;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public final class AuditJson {
  private static final PrintStream STDOUT = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);

  private AuditJson() {
    throw new UnsupportedOperationException("Utility class");
  }

  public static void writeAuthEvent(String event, String username) {
    StringBuilder json = new StringBuilder(128);
    json.append("SQ_AUTH_AUDIT {");
    appendField(json, "timestamp", Instant.now().toString());
    json.append(',');
    appendField(json, "event", event);
    json.append(',');
    json.append("\"username\":");
    appendNullableString(json, username);
    json.append('}');
    STDOUT.println(json);
  }

  public static void writeDiagnostic(String event, String detail) {
    StringBuilder json = new StringBuilder(128);
    json.append("SQ_AUTH_AUDIT_AGENT {");
    appendField(json, "timestamp", Instant.now().toString());
    json.append(',');
    appendField(json, "event", event);
    if (detail != null) {
      json.append(',');
      appendField(json, "detail", detail);
    }
    json.append('}');
    STDOUT.println(json);
  }

  public static boolean isVerifiedInteractiveLoginSource(Object source) {
    if (source == null) {
      return false;
    }
    try {
      Method getMethod = source.getClass().getMethod("getMethod");
      Object method = getMethod.invoke(source);
      if (method == null) {
        return false;
      }
      String name = method.toString();
      return "FORM".equals(name) || "OAUTH2".equals(name) || "SSO".equals(name);
    } catch (ReflectiveOperationException | RuntimeException e) {
      return false;
    }
  }

  private static void appendField(StringBuilder json, String name, String value) {
    json.append('"').append(name).append("\":");
    appendNullableString(json, value);
  }

  private static void appendNullableString(StringBuilder json, String value) {
    if (value == null) {
      json.append("null");
      return;
    }
    json.append('"');
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '"':
          json.append("\\\"");
          break;
        case '\\':
          json.append("\\\\");
          break;
        case '\b':
          json.append("\\b");
          break;
        case '\f':
          json.append("\\f");
          break;
        case '\n':
          json.append("\\n");
          break;
        case '\r':
          json.append("\\r");
          break;
        case '\t':
          json.append("\\t");
          break;
        default:
          if (c < 0x20) {
            json.append("\\u");
            String hex = Integer.toHexString(c);
            for (int pad = hex.length(); pad < 4; pad++) {
              json.append('0');
            }
            json.append(hex);
          } else {
            json.append(c);
          }
      }
    }
    json.append('"');
  }
}
