package io.vanillabp.electioncache.hazelcast;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import io.vanillabp.integration.test.utils.CapturedOutput;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * Holds that the log tells "the cache is shared" from "the cache exists". A member which found
 * nobody works and answers every call, but it shares nothing. So the size of the cluster is the
 * one number which has to be readable without a debugger.
 */
@ExtendWith(SuppressOutputExtension.class)
public class ClusterVisibilityTest {

  @Test
  @DisplayName("A node which is alone says so at startup and keeps saying it")
  public void aNodeWhichIsAloneSaysSo(
      final CapturedOutput output) {

    final var properties = TestCluster
        .properties("cluster-visibility-alone-test", TestCluster.seedRange());
    // often enough for the test to see the warning twice
    properties.setAloneReminderInterval("PT0.1S");

    final var member = ElectionCacheMember
        .start(properties, "taxi-ride", Duration.ofHours(1), Duration.ofMinutes(5), null);

    try {
      assertThat(output.getAll()).contains("cluster-visibility-alone-test");
      assertThat(output.getAll()).contains("1 member(s)");
      assertThat(levelsOf(output, "VanillaBP shares its BPMS elections")).containsExactly("INFO");

      TestCluster
          .await(
              () -> countOf(output, "consists of this node alone") >= 2,
              "the warning about being alone to be repeated");
      assertThat(levelsOf(output, "consists of this node alone")).containsOnly("WARN");
    } finally {
      member.close();
    }

  }

  @Test
  @DisplayName("A member joining and leaving is logged at DEBUG with the size after it")
  public void everyMembershipChangeIsLogged(
      final CapturedOutput output) {

    final var seeds = TestCluster.seedRange();

    final var first = ElectionCacheMember
        .start(
            TestCluster.properties("cluster-visibility-membership-test", seeds),
            "taxi-ride",
            Duration.ofHours(1),
            Duration.ofMinutes(5),
            null);

    try {
      final var second = ElectionCacheMember
          .start(
              TestCluster.properties("cluster-visibility-membership-test", seeds),
              "taxi-ride",
              Duration.ofHours(1),
              Duration.ofMinutes(5),
              null);

      TestCluster
          .await(
              () -> output.getAll().contains("joined Hazelcast cluster"),
              "the line about the second member joining");
      assertThat(output.getAll()).contains("2 member(s)");

      second.close();

      TestCluster
          .await(
              () -> output.getAll().contains("left Hazelcast cluster"),
              "the line about the second member leaving");
      assertThat(output.getAll()).contains("one probing walk");

      // nodes come and go with every deployment. Nobody has to act on that, and a node which
      // ends up alone has a warning of its own
      assertThat(levelsOf(output, "joined Hazelcast cluster")).containsOnly("DEBUG");
      assertThat(levelsOf(output, "left Hazelcast cluster")).containsOnly("DEBUG");
    } finally {
      first.close();
    }

  }

  /**
   * The levels at which a sentence was logged. The console pattern of logback writes the level in
   * front of the message.
   */
  private static List<String> levelsOf(
      final CapturedOutput output,
      final String sentence) {

    return output
        .getAll()
        .lines()
        .filter(line -> line.contains(sentence))
        .map(line -> Stream
            .of("DEBUG", "INFO", "WARN", "ERROR")
            .filter(level -> line.contains(" %s ".formatted(level)))
            .findFirst()
            .orElse(line))
        .toList();

  }

  private static int countOf(
      final CapturedOutput output,
      final String sentence) {

    return output.getAll().split(sentence, -1).length - 1;

  }

}
