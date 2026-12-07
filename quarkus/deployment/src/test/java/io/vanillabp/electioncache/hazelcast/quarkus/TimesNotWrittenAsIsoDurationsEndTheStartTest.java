package io.vanillabp.electioncache.hazelcast.quarkus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * Holds that the intervals of this cache take an ISO-8601 duration only on Quarkus as well. An
 * application which wrote a number without a unit, or a short form like <code>30s</code>, does not
 * start. The message names both keys at once and shows what to write instead, so one restart is
 * enough. It uses the same words as the keys of the platform.
 */
@ExtendWith(SuppressOutputExtension.class)
public class TimesNotWrittenAsIsoDurationsEndTheStartTest {

  @RegisterExtension
  static final QuarkusExtensionTest theApplication = new QuarkusExtensionTest()
      .setArchiveProducer(() -> ShrinkWrap
          .create(JavaArchive.class)
          .addAsResource("times-not-iso-durations/application.yaml", "application.yaml")
          .addAsResource("META-INF/workflow-module", "META-INF/workflow-module"))
      .assertException(failure -> {
        var cause = failure;
        while ((cause.getCause() != null) && !(cause instanceof IllegalStateException)) {
          cause = cause.getCause();
        }
        assertThat(cause)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage(
                """
                    A key which holds a time takes an ISO-8601 duration only, such as 'PT10S', 'PT5M' or 'P7D'. \
                    Spring Boot and Quarkus read the other forms differently, so VanillaBP reads none of them. \
                    Change these values:
                      'vanillabp.workflow-adapter-cache.hazelcast.alone-reminder-interval' is 300, a number without a unit. \
                    Spring Boot reads such a number as milliseconds and Quarkus as seconds, so VanillaBP reads neither. \
                    Write an ISO-8601 duration: 'PT0.3S' if you meant 300 milliseconds, or 'PT5M' if you meant 300 seconds.
                      'vanillabp.workflow-adapter-cache.hazelcast.failure-log-interval' is '30s'. \
                    Write it as an ISO-8601 duration: 'PT30S'.""");
      });

  @Test
  @DisplayName("A number without a unit and a short form end the start in one message, which says what to write")
  public void theStartEnds() {

    fail("the application started although its intervals are no ISO-8601 durations");

  }

}
