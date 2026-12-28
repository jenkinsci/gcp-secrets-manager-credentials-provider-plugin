package io.jenkins.plugins.credentials.gcp.secretsmanager;

import com.cloudbees.plugins.credentials.CredentialsScope;
import com.cloudbees.plugins.credentials.CredentialsUnavailableException;
import com.cloudbees.plugins.credentials.impl.BaseStandardCredentials;
import com.google.common.base.Suppliers;
import com.oracle.cloud.baremetal.jenkins.credentials.BaremetalCloudCredentials;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.util.Secret;
import io.jenkins.plugins.credentials.gcp.secretsmanager.config.Messages;
import java.io.Serializable;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import net.sf.json.JSONException;
import net.sf.json.JSONObject;
import net.sf.json.util.JSONUtils;
import org.jenkinsci.plugins.variant.OptionalExtension;

/**
 * API key of Oracle Cloud Infrastructure, stored as JSON. The fields have the names of the OCI
 * configuration file: tenancy, user, fingerprint, region, key_content and, optionally, pass_phrase.
 */
public class GcpOciCredentials extends BaseStandardCredentials
    implements BaremetalCloudCredentials {

  private static final long serialVersionUID = 1L;

  private final com.google.common.base.Supplier<Secret> json;

  public GcpOciCredentials(
      CredentialsScope scope, String id, String description, Supplier<Secret> json) {
    super(scope, id, description);
    // The OCI plugin reads the fields one by one, so don't call Secret Manager for each of them.
    this.json =
        Suppliers.memoizeWithExpiration(
            (com.google.common.base.Supplier<Secret> & Serializable) json::get,
            1,
            TimeUnit.MINUTES);
  }

  @Override
  public String getFingerprint() {
    return get("fingerprint");
  }

  @Override
  public String getApikey() {
    return get("key_content");
  }

  @Override
  public String getPassphrase() {
    return getOrEmpty("pass_phrase");
  }

  @Override
  public String getTenantId() {
    return get("tenancy");
  }

  @Override
  public String getUserId() {
    return get("user");
  }

  @Override
  public String getRegionId() {
    return get("region");
  }

  @Override
  public boolean isInstancePrincipals() {
    return false;
  }

  private String get(String field) {
    final String value = getOrEmpty(field);
    if (value.isEmpty()) {
      throw invalid();
    }
    return value;
  }

  private String getOrEmpty(String field) {
    final Object value = parse().get(field);
    // Without this check, a JSON null becomes the text "null".
    return JSONUtils.isNull(value) ? "" : value.toString();
  }

  private JSONObject parse() {
    final String value = json.get().getPlainText();
    try {
      final JSONObject key = JSONObject.fromObject(value);
      if (key.isNullObject()) {
        throw invalid();
      }
      return key;
    } catch (JSONException e) {
      // No cause: the message of the parser can contain the secret.
      throw invalid();
    }
  }

  private CredentialsUnavailableException invalid() {
    return new CredentialsUnavailableException("secret", Messages.invalidOciSecret(getId()));
  }

  @OptionalExtension(requirePlugins = {"oracle-cloud-infrastructure-compute"})
  @SuppressWarnings("unused")
  public static class DescriptorImpl extends BaseStandardCredentialsDescriptor {
    @Override
    @NonNull
    public String getDisplayName() {
      return Messages.oci();
    }
  }
}
