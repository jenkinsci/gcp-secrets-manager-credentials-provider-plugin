package io.jenkins.plugins.credentials.gcp.secretsmanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloudbees.plugins.credentials.CredentialsProvider;
import com.cloudbees.plugins.credentials.CredentialsUnavailableException;
import com.cloudbees.plugins.credentials.common.StandardCredentials;
import com.oracle.cloud.baremetal.jenkins.BaremetalCloud;
import com.oracle.cloud.baremetal.jenkins.credentials.BaremetalCloudCredentials;
import hudson.security.ACL;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestExtension;

public class GcpOciCredentialsTest {

  private static final String SECRET =
      "{\"tenancy\": \"ocid1.tenancy.oc1..t\", \"user\": \"ocid1.user.oc1..u\","
          + " \"fingerprint\": \"aa:bb\", \"region\": \"us-ashburn-1\","
          + " \"key_content\": \"line 1\\nline 2\\n\"}";

  @Rule public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void resolvesTheApiKey() {
    // The lookup that the OCI plugin uses for a cloud.
    BaremetalCloudCredentials found =
        (BaremetalCloudCredentials)
            BaremetalCloud.matchCredentials(BaremetalCloudCredentials.class, "oci");

    assertThat(found.getTenantId()).isEqualTo("ocid1.tenancy.oc1..t");
    assertThat(found.getUserId()).isEqualTo("ocid1.user.oc1..u");
    assertThat(found.getFingerprint()).isEqualTo("aa:bb");
    assertThat(found.getRegionId()).isEqualTo("us-ashburn-1");
    assertThat(found.getApikey()).isEqualTo("line 1\nline 2\n");
    assertThat(found.getPassphrase()).isEmpty();
    assertThat(found.isInstancePrincipals()).isFalse();
  }

  @Test
  public void jobDoesNotSeeSystemScope() throws Exception {
    assertThat(
            CredentialsProvider.lookupCredentials(
                BaremetalCloudCredentials.class,
                jenkins.createFreeStyleProject(),
                ACL.SYSTEM,
                Collections.emptyList()))
        .isEmpty();
  }

  @Test
  public void nullPassphraseIsEmpty() {
    assertThat(create("{\"pass_phrase\": null}", new AtomicInteger()).getPassphrase()).isEmpty();
  }

  @Test
  public void readsTheSecretOnceForAllFields() {
    AtomicInteger reads = new AtomicInteger();
    BaremetalCloudCredentials credentials = create(SECRET, reads);
    assertThat(reads).hasValue(0);

    credentials.getUserId();
    credentials.getApikey();
    assertThat(reads).hasValue(1);
  }

  @Test
  public void invalidSecretIsNotInTheError() {
    for (String value :
        new String[] {
          "hunter2",
          "{\"key_content\": \"hunter2\"}",
          "{hunter2",
          "null",
          "{\"user\": null, \"key_content\": \"hunter2\"}"
        }) {
      BaremetalCloudCredentials credentials = create(value, new AtomicInteger());
      assertThatThrownBy(credentials::getUserId)
          .isInstanceOf(CredentialsUnavailableException.class)
          .hasMessageNotContaining("hunter2")
          .hasNoCause();
    }
  }

  private static BaremetalCloudCredentials create(String value, AtomicInteger reads) {
    Map<String, String> labels = new HashMap<>();
    labels.put(Labels.TYPE, Type.OCI);
    labels.put(Labels.SCOPE, "system");
    return (BaremetalCloudCredentials)
        CredentialsFactory.create(
                "oci",
                "project",
                labels,
                new SecretGetter() {
                  @Override
                  public String getSecretString(String id) {
                    reads.incrementAndGet();
                    return value;
                  }

                  @Override
                  public byte[] getSecretBytes(String id) {
                    return new byte[0];
                  }
                })
            .get();
  }

  @TestExtension
  public static class TestProvider extends GcpCredentialsProvider {
    public TestProvider() {
      super(
          () ->
              Collections.<StandardCredentials>singletonList(create(SECRET, new AtomicInteger())));
    }
  }
}
