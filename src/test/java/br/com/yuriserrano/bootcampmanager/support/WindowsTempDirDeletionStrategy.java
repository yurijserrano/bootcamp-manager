package br.com.yuriserrano.bootcampmanager.support;

import java.io.IOException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.AnnotatedElementContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDirDeletionStrategy;

/**
 * Allows a short retry for transient Windows failures when removing a test directory.
 */
public final class WindowsTempDirDeletionStrategy implements TempDirDeletionStrategy {

    @Override
    public DeletionResult delete(
            Path directory, AnnotatedElementContext elementContext, ExtensionContext context)
            throws IOException {
        DeletionResult result = Standard.INSTANCE.delete(directory, elementContext, context);
        if (!OS.WINDOWS.isCurrentOs() || result.failures().size() != 1) {
            return result;
        }

        DeletionFailure failure = result.failures().getFirst();
        if (!directory.equals(failure.path())
                || !(failure.cause() instanceof DirectoryNotEmptyException)) {
            return result;
        }

        try (var entries = Files.list(directory)) {
            if (entries.findAny().isPresent()) {
                return result;
            }
        }

        // Give Windows time to finish deleting entries that the standard cleanup already removed.
        try {
            Thread.sleep(50);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return result;
        }

        return Standard.INSTANCE.delete(directory, elementContext, context);
    }
}
