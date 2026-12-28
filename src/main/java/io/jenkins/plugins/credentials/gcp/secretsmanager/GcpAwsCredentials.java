package io.jenkins.plugins.credentials.gcp.secretsmanager;

import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.BasicAWSCredentials;
import com.cloudbees.jenkins.plugins.awscredentials.BaseAmazonWebServicesCredentials;
import com.cloudbees.plugins.credentials.CredentialsScope;
import com.cloudbees.plugins.credentials.CredentialsUnavailableException;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.util.Secret;
import io.jenkins.plugins.credentials.gcp.secretsmanager.config.Messages;
import java.util.function.Supplier;
import net.sf.json.JSONException;
import net.sf.json.JSONObject;
import net.sf.json.util.JSONUtils;
import org.jenkinsci.plugins.variant.OptionalExtension;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentials;

/** AWS access key, stored as JSON with the fields AccessKeyId and SecretAccessKey. */
public class GcpAwsCredentials extends BaseAmazonWebServicesCredentials {

  private static final long serialVersionUID = 1L;

  private final Supplier<Secret> json;

  public GcpAwsCredentials(
      CredentialsScope scope, String id, String description, Supplier<Secret> json) {
    super(scope, id, description);
    this.json = json;
  }

  @Override
  public AwsCredentials resolveCredentials() {
    final String value = json.get().getPlainText();
    try {
      final JSONObject key = JSONObject.fromObject(value);
      return AwsBasicCredentials.create(get(key, "AccessKeyId"), get(key, "SecretAccessKey"));
    } catch (JSONException e) {
      // No cause: the message of the parser can contain the secret.
      throw invalid();
    }
  }

  private String get(JSONObject key, String field) {
    final Object value = key.get(field);
    // Without this check, a JSON null becomes the text "null".
    if (JSONUtils.isNull(value) || value.toString().trim().isEmpty()) {
      throw invalid();
    }
    return value.toString();
  }

  private CredentialsUnavailableException invalid() {
    return new CredentialsUnavailableException("secret", Messages.invalidAwsSecret(getId()));
  }

  @Override
  public AwsCredentials resolveCredentials(String mfaToken) {
    throw new UnsupportedOperationException("MFA is not supported");
  }

  @Deprecated
  @Override
  public AWSCredentials getCredentials() {
    final AwsCredentials credentials = resolveCredentials();
    return new BasicAWSCredentials(credentials.accessKeyId(), credentials.secretAccessKey());
  }

  @Deprecated
  @Override
  public AWSCredentials getCredentials(String mfaToken) {
    throw new UnsupportedOperationException("MFA is not supported");
  }

  @Deprecated
  @Override
  public void refresh() {
    // The secret is read on every use.
  }

  /** The ID, not the access key ID: that would read the secret just to show a list. */
  @Override
  public String getDisplayName() {
    return getId();
  }

  @OptionalExtension(requirePlugins = {"aws-credentials"})
  @SuppressWarnings("unused")
  public static class DescriptorImpl extends BaseStandardCredentialsDescriptor {
    @Override
    @NonNull
    public String getDisplayName() {
      return Messages.aws();
    }
  }
}
