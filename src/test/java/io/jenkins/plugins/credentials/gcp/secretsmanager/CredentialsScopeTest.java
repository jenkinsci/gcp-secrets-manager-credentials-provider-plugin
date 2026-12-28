package io.jenkins.plugins.credentials.gcp.secretsmanager;

import static org.assertj.core.api.Assertions.assertThat;

import com.cloudbees.plugins.credentials.CredentialsProvider;
import com.cloudbees.plugins.credentials.CredentialsScope;
import com.cloudbees.plugins.credentials.common.StandardCredentials;
import hudson.model.Item;
import hudson.model.ItemGroup;
import hudson.security.ACL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import jenkins.model.Jenkins;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestExtension;

public class CredentialsScopeTest {

  @Rule public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void jenkinsSeesEveryScope() {
    List<StandardCredentials> found =
        CredentialsProvider.lookupCredentials(
            StandardCredentials.class, (ItemGroup) Jenkins.get(), ACL.SYSTEM, Collections.emptyList());

    assertThat(ids(found)).containsExactlyInAnyOrder("no-label", "global", "system");
  }

  @Test
  public void topLevelJobDoesNotSeeSystemScope() throws Exception {
    assertThat(idsFor(jenkins.createFreeStyleProject()))
        .containsExactlyInAnyOrder("no-label", "global");
  }

  @Test
  public void jobInFolderDoesNotSeeSystemScope() throws Exception {
    assertThat(
            idsFor(
                jenkins
                    .createFolder("folder")
                    .createProject(hudson.model.FreeStyleProject.class, "job")))
        .containsExactlyInAnyOrder("no-label", "global");
  }

  @Test
  public void folderDoesNotSeeSystemScope() throws Exception {
    List<StandardCredentials> found =
        CredentialsProvider.lookupCredentials(
            StandardCredentials.class,
            (ItemGroup) jenkins.createFolder("folder"),
            ACL.SYSTEM,
            Collections.emptyList());

    assertThat(ids(found)).containsExactlyInAnyOrder("no-label", "global");
  }

  @Test
  public void everyTypeHasTheScopeOfItsLabel() {
    for (String type :
        Arrays.asList(
            Type.STRING,
            Type.FILE,
            Type.USERNAME_PASSWORD,
            Type.SSH_USER_PRIVATE_KEY,
            Type.CERTIFICATE)) {
      assertThat(create("id", type, "system").get().getScope())
          .as(type)
          .isEqualTo(CredentialsScope.SYSTEM);
    }
  }

  @Test
  public void unknownScopeIsSkipped() {
    assertThat(create("id", Type.STRING, "sytem")).isEmpty();
  }

  private static List<String> idsFor(Item item) {
    return ids(
        CredentialsProvider.lookupCredentials(
            StandardCredentials.class, item, ACL.SYSTEM, Collections.emptyList()));
  }

  private static List<String> ids(List<StandardCredentials> credentials) {
    return credentials.stream().map(StandardCredentials::getId).collect(Collectors.toList());
  }

  private static Optional<StandardCredentials> create(String name, String type, String scope) {
    Map<String, String> labels = new HashMap<>();
    labels.put(Labels.TYPE, type);
    if (scope != null) {
      labels.put(Labels.SCOPE, scope);
    }
    return CredentialsFactory.create(name, "project", labels, null);
  }

  private static Collection<StandardCredentials> testCredentials() {
    Collection<StandardCredentials> credentials = new ArrayList<>();
    create("no-label", Type.SSH_USER_PRIVATE_KEY, null).ifPresent(credentials::add);
    create("global", Type.SSH_USER_PRIVATE_KEY, "global").ifPresent(credentials::add);
    create("system", Type.SSH_USER_PRIVATE_KEY, "system").ifPresent(credentials::add);
    return credentials;
  }

  @TestExtension
  public static class TestProvider extends GcpCredentialsProvider {
    public TestProvider() {
      super(CredentialsScopeTest::testCredentials);
    }
  }
}
