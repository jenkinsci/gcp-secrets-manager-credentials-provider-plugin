package io.jenkins.plugins.credentials.gcp.secretsmanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloudbees.jenkins.plugins.awscredentials.AWSCredentialsHelper;
import com.cloudbees.jenkins.plugins.awscredentials.AmazonWebServicesCredentials;
import com.cloudbees.plugins.credentials.CredentialsProvider;
import com.cloudbees.plugins.credentials.CredentialsUnavailableException;
import com.cloudbees.plugins.credentials.common.StandardCredentials;
import hudson.security.ACL;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import jenkins.model.Jenkins;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestExtension;
import software.amazon.awssdk.auth.credentials.AwsCredentials;

public class GcpAwsCredentialsTest {

  @Rule public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void resolvesTheAccessKey() {
    // The lookup that the AWS plugins use for a cloud.
    AmazonWebServicesCredentials found = AWSCredentialsHelper.getCredentials("aws", Jenkins.get());

    AwsCredentials key = found.resolveCredentials();
    assertThat(key.accessKeyId()).isEqualTo("AKIDEXAMPLE");
    assertThat(key.secretAccessKey()).isEqualTo("example-secret");
    assertThat(found.getCredentials().getAWSAccessKeyId()).isEqualTo("AKIDEXAMPLE");
    assertThat(found.getCredentials().getAWSSecretKey()).isEqualTo("example-secret");
  }

  @Test
  public void jobDoesNotSeeSystemScope() throws Exception {
    assertThat(
            CredentialsProvider.lookupCredentials(
                AmazonWebServicesCredentials.class,
                jenkins.createFreeStyleProject(),
                ACL.SYSTEM,
                Collections.emptyList()))
        .isEmpty();
  }

  @Test
  public void invalidSecretIsNotInTheError() {
    for (String value :
        new String[] {
          "hunter2",
          "{\"AccessKeyId\": \"hunter2\"}",
          "{hunter2",
          "null",
          "{\"AccessKeyId\": null, \"SecretAccessKey\": \"hunter2\"}",
          "{\"AccessKeyId\": \"\", \"SecretAccessKey\": \"hunter2\"}"
        }) {
      AmazonWebServicesCredentials credentials = (AmazonWebServicesCredentials) create(value);
      assertThatThrownBy(credentials::resolveCredentials)
          .isInstanceOf(CredentialsUnavailableException.class)
          .hasMessageNotContaining("hunter2")
          .hasNoCause();
    }
  }

  private static StandardCredentials create(String value) {
    Map<String, String> labels = new HashMap<>();
    labels.put(Labels.TYPE, Type.AWS);
    labels.put(Labels.SCOPE, "system");
    return CredentialsFactory.create(
            "aws",
            "project",
            labels,
            new SecretGetter() {
              @Override
              public String getSecretString(String id) {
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
              Collections.singletonList(
                  create(
                      "{\"AccessKeyId\": \"AKIDEXAMPLE\", \"SecretAccessKey\": \"example-secret\"}")));
    }
  }
}
