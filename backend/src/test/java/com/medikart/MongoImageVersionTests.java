package com.medikart;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Local development, CI and tests must run the same MongoDB image (4.6, 4.28 CI fix). The tag is
 * written in three places; this test fails as soon as one of them differs. No Docker needed.
 */
class MongoImageVersionTests {

    private static final Pattern MONGO_TAG = Pattern.compile("mongo:(\\d+\\.\\d+\\.\\d+)");

    // Maven runs the tests from backend/, so the repository root is the parent folder.
    private static final Path REPOSITORY_ROOT = Path.of("..");

    private static String tagIn(String relativePath) throws IOException {
        String text = Files.readString(REPOSITORY_ROOT.resolve(relativePath));
        Matcher matcher = MONGO_TAG.matcher(text);
        assertThat(matcher.find()).as("a mongo:X.Y.Z image in %s", relativePath).isTrue();
        String tag = matcher.group(1);
        while (matcher.find()) {
            assertThat(matcher.group(1))
                    .as("every mongo image in %s", relativePath)
                    .isEqualTo(tag);
        }
        return tag;
    }

    @Test
    void testcontainersComposeAndCiUseTheSameMongoTag() throws IOException {
        String testcontainers = TestcontainersConfiguration.MONGO_IMAGE.getVersionPart();
        assertThat(tagIn("infra/docker-compose.yml")).isEqualTo(testcontainers);
        assertThat(tagIn(".github/workflows/ci.yml")).isEqualTo(testcontainers);
    }

    @Test
    void mongoIsAn80PatchThatStartsOnLinuxKernel619AndLater() {
        // Same major as the Atlas cluster (8.0); 8.0.37 is the first patch that starts on the
        // Ubuntu 7.0 kernels of the GitHub runners (SERVER-121912, SERVER-131779).
        String[] parts =
                TestcontainersConfiguration.MONGO_IMAGE.getVersionPart().split("\\.");
        assertThat(parts[0] + "." + parts[1]).isEqualTo("8.0");
        assertThat(Integer.parseInt(parts[2])).isGreaterThanOrEqualTo(37);
    }
}
