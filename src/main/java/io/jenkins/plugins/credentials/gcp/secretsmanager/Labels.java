package io.jenkins.plugins.credentials.gcp.secretsmanager;

import com.cloudbees.plugins.credentials.CredentialsScope;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import java.util.Map;

public class Labels {

  public static final String TYPE = "jenkins-credentials-type";
  public static final String FILENAME = "jenkins-credentials-filename";
  public static final String FILE_EXTENSION = "jenkins-credentials-file-extension";
  public static final String USERNAME = "jenkins-credentials-username";
  public static final String SCOPE = "jenkins-credentials-scope";

  /**
   * Reads the scope label. An unknown value is an error, so that a typo hides the credential
   * instead of exposing it to every job.
   *
   * @return the scope, or null if the secret has no scope label
   */
  @CheckForNull
  public static CredentialsScope getScope(Map<String, String> labels) {
    final String scope = labels.get(SCOPE);
    if (scope == null) {
      return null;
    }
    switch (scope) {
      case "global":
        return CredentialsScope.GLOBAL;
      case "system":
        return CredentialsScope.SYSTEM;
      default:
        throw new IllegalArgumentException("Unknown value of label " + SCOPE + ": " + scope);
    }
  }
}
