package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.EnrollmentService;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliContentCompletionTest {

    private static final String SUCCESS = "Content completed successfully.";

    @Test
    void shouldCompleteContentUsingLongIdsAndReturnToMenu() {
        AtomicInteger calls = new AtomicInteger();
        String output = runCli("12\n 2147483648 \n 9223372036854775807 \n0\n",
                new CompletionService((enrollmentId, contentId) -> {
                    calls.incrementAndGet();
                    assertEquals(2147483648L, enrollmentId.longValue());
                    assertEquals(Long.MAX_VALUE, contentId.longValue());
                }));

        assertEquals(1, calls.get());
        assertTrue(output.contains("12 - Complete content"));
        assertTrue(output.contains("Enrollment ID: Content ID: " + SUCCESS));
        assertReturnedToMenu(output);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   ", "abc", "0", "-1", "9223372036854775808" })
    void shouldRejectInvalidIdsBeforeCallingService(String invalidId) {
        EnrollmentService service = new UnusedEnrollmentService();

        String invalidEnrollment = runCli("12\n" + invalidId + "\n0\n", service);
        assertTrue(invalidEnrollment.contains("Invalid enrollment ID."));
        assertFalse(invalidEnrollment.contains("Content ID:"));
        assertFalse(invalidEnrollment.contains(SUCCESS));
        assertReturnedToMenu(invalidEnrollment);

        String invalidContent = runCli("12\n1\n" + invalidId + "\n0\n", service);
        assertTrue(invalidContent.contains("Content ID: Invalid content ID."));
        assertFalse(invalidContent.contains(SUCCESS));
        assertReturnedToMenu(invalidContent);
    }

    @Test
    void shouldExitGracefullyOnEofBeforeEitherId() {
        EnrollmentService service = new UnusedEnrollmentService();
        String beforeEnrollmentId = runCli("12\n", service);
        assertTrue(beforeEnrollmentId.endsWith("Enrollment ID: "));
        assertFalse(beforeEnrollmentId.contains("Goodbye!"));

        String beforeContentId = runCli("12\n1\n", service);
        assertTrue(beforeContentId.endsWith("Content ID: "));
        assertFalse(beforeContentId.contains("Goodbye!"));
    }

    @Test
    void shouldHandleInvalidRequestWithoutExposingServiceDetails() {
        assertHandledFailure(new IllegalArgumentException("Internal service details"),
                "Enrollment not found or content not in its catalog.");
    }

    @Test
    void shouldHandlePersistenceFailureWithoutExposingServiceDetails() {
        assertHandledFailure(new IllegalStateException("Internal service details"),
                "Unable to complete content.");
    }

    private static void assertHandledFailure(RuntimeException failure, String message) {
        String output = runCli("12\n1\n2\n0\n", new CompletionService((enrollmentId, contentId) -> {
            throw failure;
        }));

        assertTrue(output.contains(message));
        assertFalse(output.contains(failure.getMessage()));
        assertFalse(output.contains(SUCCESS));
        assertReturnedToMenu(output);
    }

    private static void assertReturnedToMenu(String output) {
        assertEquals(2L, output.lines().filter("=== Bootcamp Manager ==="::equals).count());
        assertTrue(output.contains("Goodbye!"));
        assertFalse(output.contains("Invalid option."));
    }

    private static String runCli(String commands, EnrollmentService enrollmentService) {
        StringWriter output = new StringWriter();
        DeveloperLookup unusedLookup = new DeveloperLookup() {
            @Override
            public Optional<Developer> findById(long id) {
                throw new AssertionError("Unexpected developer lookup by ID");
            }

            @Override
            public List<Developer> findByName(String name) {
                throw new AssertionError("Unexpected developer lookup by name");
            }
        };

        new BootcampCli(new StringReader(commands), output, unusedLookup,
                (name, email) -> {
                    throw new AssertionError("Unexpected developer registration");
                },
                new BootcampService(Clock.systemUTC(), new InMemoryBootcampRepository()),
                enrollmentService).run();
        return output.toString();
    }

    private record CompletionService(BiConsumer<Long, Long> completion) implements EnrollmentService {
        @Override
        public Enrollment enroll(long developerId, long bootcampId) {
            throw new AssertionError("Unexpected enrollment creation");
        }

        @Override
        public Optional<Enrollment> findById(long enrollmentId) {
            throw new AssertionError("Unexpected enrollment lookup");
        }

        @Override
        public List<Enrollment> getEnrollments() {
            throw new AssertionError("Unexpected enrollment listing");
        }

        @Override
        public void completeContent(long enrollmentId, long contentId) {
            completion.accept(enrollmentId, contentId);
        }
    }
}
